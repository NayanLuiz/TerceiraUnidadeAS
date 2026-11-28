# 03 — Arquitetura

## Diagrama

```mermaid
flowchart LR
    app[App Flutter]

    subgraph TS[transacoes-service :8081]
        t_ctrl[controllers] --> t_svc[services]
        t_svc --> t_repo[repositories]
        t_svc --> t_pub[messaging: EventPublisher]
    end

    subgraph AS[alertas-service :8082]
        a_ctrl[controllers] --> a_svc[services]
        a_lis[messaging: TransacaoEventListener] --> a_svc
        a_svc --> a_rules[rules: RegraAlerta]
        a_svc --> a_repo[repositories]
    end

    tdb[(transacoes-db<br/>PostgreSQL)]
    adb[(alertas-db<br/>PostgreSQL)]
    mq{{RabbitMQ<br/>exchange financas.events}}

    app -- HTTP/JSON --> t_ctrl
    app -- HTTP/JSON --> a_ctrl
    t_repo --> tdb
    a_repo --> adb
    t_pub -- publica --> mq
    mq -- fila alertas.transacoes --> a_lis
```

## Serviços

| | `transacoes-service` | `alertas-service` |
|---|---|---|
| Porta | 8081 | 8082 |
| Banco | `transacoes-db` (PostgreSQL) | `alertas-db` (PostgreSQL) |
| Dono de | Contas, transações | Orçamentos, gasto mensal, alertas |
| Papel no RabbitMQ | Produtor | Consumidor |
| Sabe que o outro existe? | Não. Só publica no exchange. | Não. Só conhece o formato do evento. |

A única coisa que os dois serviços compartilham é o **contrato do evento** ([04](04-comunicacao-eventos.md)). Não existe biblioteca compartilhada: cada serviço tem sua própria cópia da classe do evento e do enum de categorias. Isso é proposital para que um serviço possa mudar e ser implantado sem recompilar o outro.

## Princípios adotados

1. **Database per service.** Cada serviço tem seu banco em container separado. Nenhuma consulta atravessa bancos.
2. **Sem chamada síncrona entre serviços.** Se o `transacoes-service` chamasse o `alertas-service` por HTTP, uma queda dos alertas quebraria o registro de transações.
3. **Read model local.** O `alertas-service` mantém sua própria tabela `gasto_mensal`, alimentada pelos eventos. Para calcular percentual de orçamento, ele nunca pergunta nada ao `transacoes-service`.
4. **Fila durável como amortecedor.** Eventos publicados enquanto o consumidor está fora ficam na fila e são processados quando ele volta.

## Camadas

Cada serviço segue as mesmas camadas. A dependência é sempre de cima para baixo.

| Camada | Pasta | Responsabilidade | Não pode |
|---|---|---|---|
| Apresentação | `controllers/` | Expor endpoints REST, validar formato da entrada (`@Valid`), converter DTO ↔ chamada de service | Conter regra de negócio, acessar repository |
| Apresentação (eventos) | `messaging/` (listener) | Receber mensagem do RabbitMQ e repassar ao service | Conter regra de negócio |
| Negócio | `services/` | Regras de negócio, validações de domínio, orquestração, controle transacional | Conhecer HTTP ou detalhes do RabbitMQ |
| Negócio (regras) | `rules/` (só alertas) | Uma regra de alerta por classe | Acessar banco |
| Dados | `repositories/` | CRUD e consultas com Spring Data JPA | Conter regra de negócio |
| Domínio | `models/` | Entidades JPA, enums | Depender de outras camadas |
| Transporte | `dto/` | Records de request e response | Ter lógica |
| Integração | `messaging/` (publisher) | Interface `EventPublisher` e implementação RabbitMQ | Ser usada diretamente pelo controller |
| Configuração | `config/` | Beans de RabbitMQ, CORS, conversor JSON | — |

```mermaid
flowchart TB
    c[controllers / listener] --> s[services]
    s --> r[repositories]
    s --> p[EventPublisher interface]
    s --> ru[rules]
    r --> m[models]
    s --> m
    p -. implementada por .-> rp[RabbitEventPublisher]
```

## Fluxo principal

1. O usuário lança uma despesa de R$ 290,00 em Alimentação no app.
2. O app chama `POST /transacoes` no `transacoes-service`.
3. `TransacaoController` repassa para `TransacaoService.criar(...)`.
4. O service valida as regras (RN01–RN04), salva pelo `TransacaoRepository` e confirma a transação no banco.
5. Depois do commit, o service chama `EventPublisher.publicar(evento)`. A implementação RabbitMQ envia `TRANSACAO_CRIADA` ao exchange `financas.events`.
6. O app recebe `201 Created`. A resposta não espera o processamento dos alertas.
7. Em paralelo, o `TransacaoEventListener` do `alertas-service` recebe a mensagem da fila `alertas.transacoes`.
8. `AlertaService` verifica a idempotência, atualiza `gasto_mensal`, avalia as regras e grava os alertas, tudo em uma única transação de banco.
9. O app consulta `GET /alertas?naoLidos=true` e mostra o alerta.

## Resiliência

| Cenário | Comportamento esperado |
|---|---|
| `alertas-service` fora | Transações são criadas normalmente (201). Os eventos se acumulam na fila `alertas.transacoes`. Quando o serviço volta, processa todo o acúmulo e gera os alertas. No app, as telas Orçamentos e Alertas mostram "serviço indisponível" e Contas e Transações funcionam. |
| `transacoes-service` fora | Orçamentos e alertas continuam consultáveis e editáveis. Nenhum evento novo chega. No app, Contas e Transações mostram aviso. |
| `alertas-db` fora | O listener falha ao processar. A mensagem é tentada 3 vezes e depois vai para a fila de mensagens mortas `alertas.transacoes.dlq`. Pode ser reprocessada pelo painel do RabbitMQ. |
| Mensagem inválida (JSON malformado, campo faltando) | Vai direto para a DLQ, sem travar a fila. |
| Evento entregue duas vezes | O segundo é ignorado graças à tabela `evento_processado` (RN18). |
| RabbitMQ fora | A transação é salva, mas a publicação falha e o erro fica no log. **O evento se perde** (limitação conhecida). O `alertas-service` continua atendendo HTTP. |

## Limitações conhecidas e melhorias

Estes pontos alimentam o slide de "pontos de melhoria" da apresentação.

| Limitação | Melhoria possível |
|---|---|
| Se o RabbitMQ cair entre o commit e a publicação, o evento se perde. O mesmo vale para eventos ainda na fila de envio em memória se o processo morrer. | **Transactional Outbox**: gravar o evento numa tabela `outbox` na mesma transação e publicar por um job agendado. |
| Ordem de eventos não é garantida com retry. Uma remoção processada antes da criação deixaria o gasto errado. | Número de versão por transação, ou processar fora de ordem com reconciliação. Na prática o risco é baixo porque o consumidor roda com concorrência 1. |
| Sem autenticação. | Serviço de autenticação com JWT e validação do token em cada serviço. |
| App chama cada serviço diretamente. | API Gateway (Spring Cloud Gateway) com uma única URL e roteamento. |
| Alertas só são vistos quando o app consulta. | Push notification (Firebase Cloud Messaging) disparada pelo `alertas-service`. |
| Não há como recalcular `gasto_mensal` do zero. | Endpoint de reconciliação que relê as transações, ou replay de eventos. |

# 04 — Comunicação entre serviços e eventos

## Resumo para a apresentação

O enunciado pede que o grupo explique quatro pontos sobre a comunicação.

| Pergunta | Resposta |
|---|---|
| **Quando ocorre?** | Logo depois que uma transação é criada (`POST /transacoes`) ou removida (`DELETE /transacoes/{id}`) e o commit no `transacoes-db` foi confirmado. |
| **Quem envia/inicia?** | O `transacoes-service`, pela classe `RabbitEventPublisher` (implementação da interface `EventPublisher`), chamada pelo `TransacaoService`. |
| **O que é transmitido?** | Uma mensagem JSON com os dados da transação e um `eventId` único, publicada no exchange `financas.events` com routing key `transacao.criada` ou `transacao.removida`. |
| **Como o outro serviço responde?** | O `alertas-service` não devolve resposta ao produtor (comunicação assíncrona, *fire-and-forget*). O `TransacaoEventListener` consome a mensagem da fila `alertas.transacoes`, atualiza o gasto mensal, avalia as regras e grava alertas. Ao terminar, confirma o recebimento (ack) ao RabbitMQ. Se falhar, a mensagem é retentada e depois vai para a DLQ. |

## Topologia do RabbitMQ

| Recurso | Nome | Tipo / configuração |
|---|---|---|
| Exchange principal | `financas.events` | `topic`, durável |
| Fila do consumidor | `alertas.transacoes` | durável, argumento `x-dead-letter-exchange = financas.dlx` |
| Binding | `financas.events` → `alertas.transacoes` | routing key `transacao.*` |
| Exchange de mensagens mortas | `financas.dlx` | `fanout`, durável |
| Fila de mensagens mortas | `alertas.transacoes.dlq` | durável |
| Binding DLQ | `financas.dlx` → `alertas.transacoes.dlq` | — |

```mermaid
flowchart LR
    p[transacoes-service] -- "transacao.criada<br/>transacao.removida" --> ex{{financas.events<br/>topic}}
    ex -- "transacao.*" --> q[[alertas.transacoes]]
    q --> c[alertas-service]
    q -- "rejeitada após 3 tentativas" --> dlx{{financas.dlx<br/>fanout}}
    dlx --> dlq[[alertas.transacoes.dlq]]
```

**Por que `topic`?** Um consumidor futuro, como um serviço de relatórios, pode se ligar ao mesmo exchange com outra fila sem nenhuma mudança no produtor.

### Quem cria a topologia

A fila `alertas.transacoes` **precisa existir antes do primeiro evento**. Se ela fosse criada só quando o `alertas-service` sobe, eventos publicados com ele fora do ar seriam descartados pelo exchange, por falta de fila ligada.

Por isso a topologia é carregada **pelo próprio RabbitMQ na inicialização**, a partir de `infra/rabbitmq/definitions.json` ([09](09-infra-e-execucao.md)).

- O `alertas-service` também declara exchange, fila e binding no seu `RabbitConfig`. A declaração é idempotente, mas os argumentos precisam ser **idênticos** aos do `definitions.json`. Caso contrário, o RabbitMQ recusa com `PRECONDITION_FAILED`.
- O `transacoes-service` declara só o exchange `financas.events`.

Para gerar o `definitions.json` sem erro de formato:

1. Suba o RabbitMQ.
2. Crie os recursos da tabela acima pelo painel (http://localhost:15672).
3. Exporte em *Overview → Export definitions*.

## Contrato do evento

Formato: JSON, `content-type: application/json`, mensagem persistente (`delivery_mode = 2`).

| Campo | Tipo | Obrigatório | Descrição |
|---|---|---|---|
| `eventId` | string (UUID) | sim | Identificador único do evento. Usado para idempotência. |
| `tipo` | string | sim | `TRANSACAO_CRIADA` ou `TRANSACAO_REMOVIDA` |
| `versao` | inteiro | sim | Versão do contrato. Começa em `1`. |
| `ocorridoEm` | string (ISO-8601 UTC) | sim | Momento em que o evento foi gerado |
| `transacaoId` | inteiro | sim | Id da transação no `transacoes-service` |
| `usuarioId` | inteiro | sim | Dono da transação |
| `descricao` | string | sim | Descrição da transação, usada na mensagem do alerta |
| `categoria` | string | sim | Enum de categoria |
| `natureza` | string | sim | `RECEITA` ou `DESPESA` |
| `valorCentavos` | inteiro | sim | Valor positivo em centavos |
| `data` | string (`AAAA-MM-DD`) | sim | Data da transação. Define o mês do gasto (RN09). |

**Exemplo — `TRANSACAO_CRIADA`** (routing key `transacao.criada`)

```json
{
  "eventId": "7f1c2a4e-9b0d-4c55-8a51-2f0e6d3b9c11",
  "tipo": "TRANSACAO_CRIADA",
  "versao": 1,
  "ocorridoEm": "2026-11-28T14:03:12Z",
  "transacaoId": 42,
  "usuarioId": 1,
  "descricao": "Supermercado",
  "categoria": "ALIMENTACAO",
  "natureza": "DESPESA",
  "valorCentavos": 29000,
  "data": "2026-11-28"
}
```

**Exemplo — `TRANSACAO_REMOVIDA`** (routing key `transacao.removida`)

Leva os mesmos campos, com os valores da transação removida. Assim o consumidor sabe quanto subtrair sem consultar o produtor.

```json
{
  "eventId": "c3d9e0b2-11aa-4f7e-9e3c-5b8a0d2f7e44",
  "tipo": "TRANSACAO_REMOVIDA",
  "versao": 1,
  "ocorridoEm": "2026-11-28T15:20:00Z",
  "transacaoId": 42,
  "usuarioId": 1,
  "descricao": "Supermercado",
  "categoria": "ALIMENTACAO",
  "natureza": "DESPESA",
  "valorCentavos": 29000,
  "data": "2026-11-28"
}
```

### Evolução do contrato

- Adicionar campo opcional não quebra o consumidor. O consumidor deve ignorar campos desconhecidos.
- Remover ou renomear campo exige `versao: 2`, e o consumidor passa a tratar as duas versões durante a transição.

## Lado produtor (`transacoes-service`)

- A publicação acontece **depois do commit** da transação no banco. Assim nunca se publica evento de algo que não foi salvo.
  - `TransacaoService.criar(...)` salva pelo repository (transação de banco própria) e só depois chama `eventPublisher.publicar(...)`.
  - `TransacaoService.remover(...)` apaga com `DELETE ... WHERE id = ? AND usuario_id = ?` e só publica se a linha saiu. Com dois DELETE simultâneos da mesma transação, um recebe 204 e o outro 404, e sai **um** `TRANSACAO_REMOVIDA`.
- O envio ao RabbitMQ roda numa thread própria (`eventosExecutor` em `RabbitConfig`), não na thread da requisição. O `POST` e o `DELETE` respondem sem esperar o broker.
  - Uma única thread envia, então os eventos saem na ordem em que foram gerados.
  - A fila dessa thread fica em memória, com até 1000 eventos. Cheia, o evento é descartado e logado.
  - No desligamento, o serviço espera até 10 s para enviar o que ainda está na fila.
- Se a publicação falhar, o erro é registrado em log com o `eventId` e a resposta HTTP continua 201. Ver a limitação em [03](03-arquitetura.md#limitações-conhecidas-e-melhorias).
- A mensagem leva só o JSON e `content_type: application/json`. O header `__TypeId__`, que o Spring AMQP põe por padrão com o nome da classe Java, é desligado: o consumidor lê o JSON pelo contrato, não por classe.
- Log: `Evento publicado eventId=... tipo=TRANSACAO_CRIADA transacaoId=42`.

## Lado consumidor (`alertas-service`)

### Algoritmo de processamento

Tudo dentro de **uma única transação de banco**:

1. Tentar inserir `eventId` em `evento_processado`. Se já existir, registrar "evento duplicado ignorado", confirmar (ack) e parar.
2. Se `natureza = RECEITA`, terminar aqui. Receita não afeta gasto.
3. Calcular `anoMes` a partir de `data`.
4. Ler `gasto_mensal` de (usuário, categoria, anoMes), criando com total 0 se não existir. Guardar `totalAntes`.
5. Calcular `totalDepois`:
   - `TRANSACAO_CRIADA`: `totalAntes + valorCentavos`
   - `TRANSACAO_REMOVIDA`: `max(0, totalAntes − valorCentavos)`
6. Salvar `totalDepois`.
7. Se `tipo = TRANSACAO_CRIADA` e existe orçamento para (usuário, categoria): montar `ContextoAvaliacao` e rodar todas as `RegraAlerta`. Gravar cada alerta retornado.
8. Commit. Spring AMQP envia o ack.

Se qualquer passo lançar exceção, o rollback desfaz tudo, inclusive o registro em `evento_processado`, e a mensagem é retentada.

### Retry e DLQ

```yaml
spring:
  rabbitmq:
    listener:
      simple:
        acknowledge-mode: auto
        concurrency: 1
        max-concurrency: 1
        default-requeue-rejected: false
        retry:
          enabled: true
          max-retries: 2        # 1ª tentativa + 2 retentativas
          initial-interval: 1000ms
          multiplier: 2.0
```

- 3 tentativas, com espera de 1 s e depois 2 s. No Spring Boot 4 a propriedade é `max-retries` (retentativas, sem contar a primeira). A antiga `max-attempts` é ignorada.
- Depois disso a mensagem é rejeitada sem requeue e o RabbitMQ a encaminha para `financas.dlx` → `alertas.transacoes.dlq`.
- Concorrência 1 mantém a ordem de chegada e evita corrida na atualização de `gasto_mensal`.

## Sequência — caso normal

```mermaid
sequenceDiagram
    actor U as App Flutter
    participant T as transacoes-service
    participant TDB as transacoes-db
    participant MQ as RabbitMQ
    participant A as alertas-service
    participant ADB as alertas-db

    U->>T: POST /transacoes
    T->>TDB: INSERT transacao
    TDB-->>T: ok (commit)
    T->>MQ: publish transacao.criada
    T-->>U: 201 Created
    MQ->>A: entrega da fila alertas.transacoes
    A->>ADB: evento_processado + gasto_mensal + alertas (1 transação)
    A-->>MQ: ack
    U->>A: GET /alertas?naoLidos=true
    A-->>U: 200 [alertas]
```

## Sequência — `alertas-service` fora do ar

```mermaid
sequenceDiagram
    actor U as App Flutter
    participant T as transacoes-service
    participant MQ as RabbitMQ
    participant A as alertas-service

    Note over A: fora do ar
    U->>T: POST /transacoes
    T->>MQ: publish transacao.criada
    T-->>U: 201 Created
    Note over MQ: mensagem fica na fila alertas.transacoes
    Note over A: volta ao ar
    MQ->>A: entrega das mensagens acumuladas
    A-->>MQ: ack
```

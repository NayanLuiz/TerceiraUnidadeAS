# 11 — Plano de implementação

Data de entrega: **30/11/2026** · Data da apresentação: _(preencher)_

## Divisão entre 2 pessoas

A divisão é **vertical**: cada pessoa é dona de um microsserviço do banco até as telas do app que o consomem. Assim cada uma explica a própria parte na apresentação.

| | Pessoa A — Nayan Luiz | Pessoa B — Guga |
|---|---|---|
| Microsserviço | `transacoes-service` (produtor) | `alertas-service` (consumidor) |
| Infra | `docker-compose.yml`, `Dockerfile` dos dois serviços | `definitions.json` do RabbitMQ (topologia, retry, DLQ) |
| SOLID / padrão | DIP (`EventPublisher`) | OCP + Strategy (`RegraAlerta`) |
| App Flutter | Base do app (projeto, navegação, config de URLs, cliente HTTP) + telas Contas e Transações | Telas Orçamentos e Alertas |
| Apresentação | Consolida os slides, opera o app na demo | Grava o vídeo plano B, opera terminal e painel do RabbitMQ na demo |
| Juntos | Fase 3 (integração e casos de teste), revisão cruzada de PRs, ensaio | |

**Por que essa divisão equilibra.** O `alertas-service` tem mais lógica (regras, idempotência, retry e DLQ). Em troca, A fica com a infra geral e a base do app Flutter.

**Revisão cruzada.** Todo PR de A é revisado por B e vice-versa. Assim os dois conhecem o código inteiro para a apresentação.

## Como trabalhar em paralelo sem esperar o outro

O contrato do evento ([04](04-comunicacao-eventos.md)) e as APIs ([05](05-apis.md)) já estão fechados. Ninguém precisa esperar o outro terminar:

- **B testa o consumidor sem o produtor pronto.** Publique o JSON de exemplo do doc 04 direto no exchange `financas.events` pelo painel do RabbitMQ (*Exchanges → financas.events → Publish message*), com routing key `transacao.criada`.
- **A testa o produtor sem o consumidor pronto.** Confira as mensagens acumulando na fila `alertas.transacoes` pelo painel (*Queues → Get messages*).
- **As telas do app podem começar com dados falsos.** O repository devolve uma lista fixa até a API existir.

## Ordem e marcos

| Marco | Quem | Entrega | Destrava |
|---|---|---|---|
| M1 | A | Fase 0: repositório, projetos gerados, infra subindo | Todo o resto |
| M1 | B | `definitions.json` com a fila `alertas.transacoes` e a DLQ | Testes de produtor e consumidor |
| M2 | A | `POST /transacoes` publicando evento real | Teste ponta a ponta |
| M2 | B | Listener processando evento e gerando alerta | Teste ponta a ponta |
| M3 | A + B | Fase 3: tudo em `docker compose`, CT01–CT22 rodados | Demo |
| M4 | A + B | App completo, slides, ensaio | Apresentação |

## Fase 0 — Preparação (A, com B no RabbitMQ)

- [x] **A + B** — Confirmar a stack ([ADR-003](12-decisoes.md#adr-003--spring-boot-e-java-21))
- [x] **A** — `git init`, criar o repositório no GitHub, adicionar B
- [x] **A** — `.gitignore` (Java, Maven, Flutter, IDEs)
- [x] **A** — Gerar os dois projetos no Spring Initializr (Maven, Java 21, Spring Boot 4.2.0). Dependências: Spring Web, Spring Data JPA, PostgreSQL Driver, Flyway Migration, Spring for RabbitMQ, Validation, Spring Boot Actuator.
- [x] **A** — Criar a estrutura de pacotes dos dois serviços ([08](08-estrutura-e-convencoes.md))
- [x] **A** — `docker-compose.yml` com RabbitMQ e os dois Postgres, `application.yml` e `Dockerfile` dos dois serviços (os volumes do RabbitMQ estão comentados até B criar os arquivos)
- [x] **B** — `infra/rabbitmq/rabbitmq.conf` e `definitions.json` (exportado do painel)
- [x] **A + B** — Verificar: `docker compose up -d` sobe a infra e o painel mostra a fila `alertas.transacoes`

## Fase 1 — `transacoes-service` (A)

- [x] `V1__init.sql` (tabelas `conta` e `transacao`)
- [x] Models: `Conta`, `Transacao`, enums `TipoConta`, `Natureza`, `Categoria`
- [x] Repositories, com consulta de saldo atual
- [x] `ContaService` e `ContaController` (RF01, RF02)
- [x] `TransacaoService`, com validações RN01–RN04
- [x] `TransacaoController` (RF03–RF06) e DTOs
- [x] `ApiExceptionHandler` com `ProblemDetail` e header `X-Usuario-Id` obrigatório
- [x] `EventPublisher`, `RabbitEventPublisher`, `TransacaoEvent` e publicação pós-commit (RF07, RF08)
- [x] `CorsConfig`
- [x] Testes: `TransacaoServiceTest` com `FakeEventPublisher`, `TransacaoControllerTest` (também `ContaServiceTest` e `ContaControllerTest`: 35 testes)
- [x] `requests.http`
- [x] Verificar: criar uma transação e ver a mensagem chegar na fila pelo painel. Conferido com uma fila temporária ligada a `transacao.*`, porque `alertas.transacoes` só existe depois do `definitions.json` de B. CT01–CT06 também passaram no container.

## Fase 2 — `alertas-service` (B)

- [x] `V1__init.sql` (`orcamento`, `gasto_mensal`, `alerta`, `evento_processado`)
- [x] Models e repositories
- [x] `OrcamentoService` e `OrcamentoController` (RF09–RF11), com gasto e percentual
- [x] `RegraAlerta`, `ContextoAvaliacao` e as três regras (RN12–RN14)
- [x] Testes unitários de cada regra, incluindo as bordas da tabela CT10–CT14
- [x] `AlertaService`: idempotência, atualização do gasto, aplicação das regras (RF12, RF13)
- [x] `TransacaoEventListener` e `RabbitConfig`, com retry e DLQ (argumentos iguais aos do `definitions.json`)
- [x] `AlertaController` (RF14, RF15)
- [x] `CorsConfig`, `ApiExceptionHandler`. Pode copiar o de A, já que cada serviço tem sua cópia.
- [x] Testes: `AlertaServiceTest` (evento duplicado, remoção com piso zero, receita ignorada). Também `OrcamentoServiceTest`, controllers e `TransacaoEventListenerTest`: 73 testes.
- [x] `requests.http`
- [x] Verificar: evento publicado pelo painel gera gasto e alerta no banco

## Fase 3 — Integração (A + B)

- [x] **A** — `Dockerfile` dos dois serviços
- [ ] **A + B** — `docker compose up -d --build` sobe tudo do zero. Lado A conferido em 28/11: depois de `docker compose down -v`, o build sem cache e a subida dos 5 containers funcionaram, e os dois `/actuator/health` responderam `UP`. Lado B conferido em 28/11 com o `definitions.json` carregado: os 5 containers sobem, o `alertas-service` conecta na fila sem `PRECONDITION_FAILED` e o Flyway cria o schema. Falta repetir a partir de `docker compose down -v`.
- [x] **A** — Rodar CT01–CT06 (transações) ([10](10-testes-e-roteiro-demo.md)). O script `./infra/ct-transacoes.sh` roda os seis casos contra o compose e sai com código 1 se algum falhar. Todos passaram em 28/11.
- [x] **B** — Rodar CT07–CT18 e CT21–CT22 (alertas e eventos). O script `./infra/ct-alertas.sh` roda os casos ponta a ponta (despesas pelo `transacoes-service`; CT17 e CT18 publicando pela API do painel). Os casos passaram em 28/11 (3 execuções seguidas), conferidos com uma cópia do roteiro em Python porque a máquina não tinha `jq`. Falta rodar o próprio `.sh` numa máquina com `jq`.
- [ ] **A + B** — Rodar CT19 e CT20 (resiliência) juntos, já ensaiando a demo. Rodados uma vez por B em 28/11, os dois passaram: com o `alertas-service` parado, os `POST` responderam 201 em menos de 40 ms e os eventos foram processados ao religar. Com o `transacoes-service` parado, `/orcamentos` e `/alertas` responderam 200.

## Fase 4 — App Flutter

- [x] **A** — Projeto em `app-flutter/`, navegação inferior, URLs via `--dart-define`
- [x] **A** — Cliente HTTP base com timeout e erro "serviço indisponível" (RF17), usado pelas duas APIs
- [x] **A** — `TransacoesApi` + tela Contas (lista com saldo + cadastro)
- [x] **A** — Tela Transações (lista do mês + formulário + remover)
- [x] **B** — `AlertasApi` + tela Orçamentos (lista com barra de progresso + cadastro/edição)
- [x] **B** — Tela Alertas (lista, marcar como lido, contador de não lidos na navegação)

Versão rápida feita de uma vez em 28/11, sem testes e ainda não executada (a máquina não tinha Flutter). Simplificação em relação ao doc 08: sem a camada `repositories/` nem ViewModels, cada tela chama a API direto. Como rodar em `app-flutter/README.md`.

## Fase 5 — Apresentação

- [ ] **A** — Preencher a linha DIP da tabela "Arquivo" em [07](07-solid-e-padroes.md)
- [x] **B** — Preencher as linhas OCP, Strategy e Observer em [07](07-solid-e-padroes.md)
- [ ] **A + B** — Preencher "Dificuldades encontradas" em [10](10-testes-e-roteiro-demo.md), cada um com as suas
- [ ] **A + B** — Cada um faz os slides das partes que vai falar
- [ ] **A** — Consolidar os slides na ordem do roteiro
- [ ] **B** — Gravar vídeo da demo como plano B
- [ ] **A + B** — Ensaiar o roteiro completo pelo menos uma vez, cronometrado

## Definição de pronto

Uma tarefa está pronta quando:

1. o código está na `main` via PR revisado pela outra pessoa;
2. os testes do serviço passam (`./mvnw test`);
3. `docker compose up --build` continua subindo tudo;
4. a documentação foi atualizada, se o comportamento mudou em relação ao que está aqui.

# Finanças + Alertas — Projeto Final (PDM, 3ª unidade)

Aplicação de finanças pessoais construída em **arquitetura de microsserviços**:

- **`transacoes-service`** — contas e transações (receitas e despesas).
- **`alertas-service`** — orçamentos mensais por categoria e alertas automáticos de gasto.
- **App Flutter** — cliente mobile que consome as duas APIs.

Os serviços se comunicam **de forma assíncrona via RabbitMQ**: toda transação criada ou removida vira um evento que o serviço de alertas consome. Nenhum serviço chama o outro por HTTP, e cada um tem seu próprio banco PostgreSQL. Por isso qualquer um dos dois pode ficar fora do ar sem derrubar o outro.

> **Status:** os dois serviços e a topologia do RabbitMQ estão prontos e testados (CT01–CT22 passando). O app Flutter (`app-flutter/`) tem uma primeira versão, ainda não executada. Falta a apresentação (Fase 5). Entrega: **30/11/2026**.
> Enunciado original: [docs/PROJETO_FINAL__ARQUITETURA_-_Google_Docs.pdf](docs/PROJETO_FINAL__ARQUITETURA_-_Google_Docs.pdf)

## Grupo

| Integrante | Frente principal |
|---|---|
| A — Nayan Luiz (NayanLuiz) | `transacoes-service` + Docker Compose + base do app e telas Contas/Transações |
| B — Guga (gugucazhiz) | `alertas-service` + topologia RabbitMQ + telas Orçamentos/Alertas |

Detalhes em [docs/11-plano-de-implementacao.md](docs/11-plano-de-implementacao.md).

## Documentação

| # | Documento | Conteúdo |
|---|---|---|
| 01 | [Visão geral](docs/01-visao-geral.md) | Problema, solução, escopo, glossário |
| 02 | [Requisitos](docs/02-requisitos.md) | Requisitos funcionais, não funcionais, regras de negócio, rastreabilidade com o enunciado |
| 03 | [Arquitetura](docs/03-arquitetura.md) | Diagrama, responsabilidades, camadas, resiliência, limitações |
| 04 | [Comunicação e eventos](docs/04-comunicacao-eventos.md) | Contrato dos eventos, topologia RabbitMQ, idempotência, retry e DLQ |
| 05 | [APIs REST](docs/05-apis.md) | Endpoints, payloads e erros dos dois serviços |
| 06 | [Modelo de dados](docs/06-modelo-de-dados.md) | Tabelas e DDL de cada banco |
| 07 | [SOLID e padrões de projeto](docs/07-solid-e-padroes.md) | DIP, OCP, Strategy e Observer, com esboço de código |
| 08 | [Estrutura e convenções](docs/08-estrutura-e-convencoes.md) | Pastas, pacotes, nomes, Git |
| 09 | [Infraestrutura e execução](docs/09-infra-e-execucao.md) | Docker Compose, portas, variáveis, como rodar |
| 10 | [Testes e roteiro de demo](docs/10-testes-e-roteiro-demo.md) | Casos de teste, roteiro da apresentação |
| 11 | [Plano de implementação](docs/11-plano-de-implementacao.md) | Fases, checklist, divisão de tarefas |
| 12 | [Decisões (ADRs)](docs/12-decisoes.md) | Decisões de arquitetura e seus motivos |

## Visão rápida

```mermaid
flowchart LR
    app[App Flutter]
    trs[transacoes-service :8081]
    als[alertas-service :8082]
    tdb[(transacoes-db)]
    adb[(alertas-db)]
    mq{{RabbitMQ}}

    app -- HTTP --> trs
    app -- HTTP --> als
    trs --> tdb
    als --> adb
    trs -- "evento transacao.criada / transacao.removida" --> mq
    mq -- "fila alertas.transacoes" --> als
```

## Stack

Java 21 · Spring Boot 4 (Web, Data JPA, AMQP, Validation, Actuator) · PostgreSQL 17 · Flyway · RabbitMQ 4 · Docker Compose · Flutter

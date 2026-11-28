# 12 — Decisões de arquitetura (ADRs)

Cada decisão registra o contexto, o que foi decidido e o que se ganha e perde com isso. Status possíveis: **Proposta** (aguarda o grupo), **Aceita**, **Substituída**.

---

## ADR-001 — Tema: finanças pessoais com alertas de orçamento

**Status:** Proposta

**Contexto.** O enunciado deixa o tema livre e pede no mínimo dois serviços independentes. O grupo já conhece o domínio financeiro pelo app da unidade anterior (`trabalho-pdm`).

**Decisão.** Dividir em `transacoes-service` (registro) e `alertas-service` (orçamento e avisos).

**Consequências.**

- O domínio é conhecido, então o tempo vai para a arquitetura e não para entender regras.
- A divisão é natural: registrar dinheiro e vigiar orçamento são responsabilidades diferentes, e a segunda reage à primeira, o que encaixa em eventos.

---

## ADR-002 — Comunicação assíncrona via RabbitMQ

**Status:** Proposta

**Contexto.** O enunciado aceita REST ou mensageria e dá 1,5 ponto para "comunicação funcionando e se mantendo caso um serviço fique fora do ar".

**Decisão.** Publicar eventos de transação no RabbitMQ (exchange `topic` durável, fila durável com DLQ). Não usar nenhuma chamada HTTP entre serviços.

**Alternativa descartada.** O `transacoes-service` chamar `POST /alertas/avaliar` via REST. Com os alertas fora, seria preciso escolher entre falhar a transação (acoplamento) e perder a avaliação (inconsistência). Fazer isso direito exigiria circuit breaker, fila local e retry, ou seja, reimplementar uma fila.

**Consequências.**

- Queda do consumidor não afeta o produtor, e nada se perde.
- A demo de resiliência fica visual (mensagens acumulando no painel).
- Custo: mais um container, consistência eventual (o alerta aparece frações de segundo depois) e necessidade de idempotência.

---

## ADR-003 — Spring Boot e Java 21

**Status:** Aceita (28/11/2026)

**Contexto.** Os serviços precisam de camadas claras, injeção de dependência (para mostrar DIP) e integração com Postgres e RabbitMQ.

**Decisão.** Java 21 e Spring Boot 4.x (4.2.0 no início do projeto), com Spring Web, Data JPA, AMQP, Validation, Actuator e Flyway. Build com Maven.

**Alternativa.** NestJS (TypeScript) com TypeORM e `@golevelup/nestjs-rabbitmq` ou `amqplib`. A arquitetura, o contrato de eventos, as APIs e o modelo de dados desta documentação continuam valendo. Mudariam só a [estrutura de pastas](08-estrutura-e-convencoes.md) e os exemplos de código. Escolher NestJS se a maioria do grupo tiver mais familiaridade com TypeScript do que com Java.

**Consequências.** Spring injeta `List<RegraAlerta>` automaticamente (Strategy quase sem código extra) e tem retry e DLQ por configuração. O custo é uma curva de aprendizado maior para quem nunca usou Spring.

---

## ADR-004 — Um PostgreSQL por serviço, em containers separados

**Status:** Proposta

**Contexto.** O enunciado exige banco próprio e isolado por serviço.

**Decisão.** Dois containers `postgres:17` (`transacoes-db`, `alertas-db`), cada um com usuário e senha próprios. Schema versionado com Flyway.

**Alternativa descartada.** Um Postgres com dois schemas. É mais leve, mas a queda do banco derrubaria os dois serviços e o isolamento ficaria menos evidente na apresentação.

**Consequências.** O isolamento é visível no `docker-compose.yml`. O custo é um pouco mais de memória.

---

## ADR-005 — Read model local de gasto no `alertas-service`

**Status:** Proposta

**Contexto.** Para saber se o orçamento estourou, o serviço de alertas precisa do total gasto no mês por categoria, e esse dado nasce no `transacoes-service`.

**Decisão.** O `alertas-service` mantém a tabela `gasto_mensal`, atualizada a cada evento. Nunca consulta o `transacoes-service`.

**Consequências.**

- O serviço de alertas funciona sozinho.
- O custo é que o dado fica duplicado e pode divergir se um evento se perder (ver ADR-008). Uma reconciliação fica como melhoria futura.

---

## ADR-006 — Sem API Gateway

**Status:** Proposta

**Contexto.** O enunciado não exige gateway. O app precisa falar com dois serviços.

**Decisão.** O app conhece as duas URLs (via `--dart-define`) e chama cada serviço direto.

**Consequências.**

- Menos um componente para construir e explicar.
- O app consegue detectar qual serviço caiu e degradar só a tela afetada.
- Gateway fica como ponto de melhoria.

---

## ADR-007 — Sem autenticação; usuário identificado por header

**Status:** Proposta

**Contexto.** Autenticação não é requisito do enunciado e consumiria tempo sem pontuar.

**Decisão.** Todo endpoint de negócio exige o header `X-Usuario-Id`. O app usa um id fixo, configurável.

**Consequências.** Os dados já são separados por usuário (pronto para autenticação futura), mas qualquer cliente pode se passar por outro usuário. Aceitável para trabalho acadêmico rodando localmente, **não** para produção.

---

## ADR-008 — Publicação após o commit, sem Outbox

**Status:** Proposta

**Contexto.** Salvar a transação e publicar o evento são duas operações em sistemas diferentes. Não existe transação atômica entre Postgres e RabbitMQ.

**Decisão.** Publicar logo após o commit. Se a publicação falhar, registrar o erro em log e seguir.

**Alternativa adiada.** Transactional Outbox: gravar o evento numa tabela na mesma transação e publicar por um job. É a solução correta, mas dobra o esforço do produtor.

**Consequências.** Com o RabbitMQ fora, eventos podem se perder e o gasto do `alertas-service` fica menor que o real. A limitação é registrada e vira ponto de melhoria na apresentação.

---

## ADR-009 — Topologia do RabbitMQ declarada na inicialização do broker

**Status:** Proposta

**Contexto.** Se a fila `alertas.transacoes` só fosse criada quando o `alertas-service` sobe, eventos publicados antes disso seriam descartados, justamente no cenário de resiliência.

**Decisão.** O RabbitMQ carrega `infra/rabbitmq/definitions.json` ao iniciar, com exchanges, filas, DLQ e bindings. O `alertas-service` também declara os mesmos recursos, com argumentos idênticos.

**Consequências.** A fila existe desde o primeiro segundo, independentemente da ordem de subida. O custo é manter o JSON em sincronia com o `RabbitConfig`.

---

## ADR-010 — Dinheiro como inteiro em centavos

**Status:** Proposta

**Contexto.** `double` tem erro de arredondamento (`0.1 + 0.2 != 0.3`).

**Decisão.** Todo valor monetário é `long` em centavos no Java, `BIGINT` no banco e inteiro no JSON. Formatação em reais só na exibição (app e mensagem do alerta).

**Consequências.** As contas ficam exatas e as porcentagens são calculadas com multiplicação inteira. O custo é lembrar de converter na UI.

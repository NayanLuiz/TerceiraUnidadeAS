# 10 — Testes e roteiro da demonstração

## Estratégia de testes

| Nível | O quê | Ferramenta |
|---|---|---|
| Unitário — regras | Cada `RegraAlerta` com casos de borda (79%, 80%, 100%, 101%) | JUnit 5 |
| Unitário — services | `TransacaoService` com `FakeEventPublisher`. `AlertaService` com repositories mockados. | JUnit 5 + Mockito |
| Controller | Validação de entrada, status HTTP, formato de erro | `@WebMvcTest` + MockMvc |
| Integração (opcional) | Serviço + Postgres + RabbitMQ reais | Testcontainers |
| Manual / aceitação | Cenários abaixo via `requests.http`, curl ou app. CT01–CT06 também rodam em `./infra/ct-transacoes.sh`, e CT05, CT07–CT18, CT21 e CT22 em `./infra/ct-alertas.sh`. | — |

Meta mínima (RNF10): todas as regras e os dois services principais cobertos por testes unitários.

## Casos de teste de aceitação

| ID | Cenário | Passos | Resultado esperado |
|---|---|---|---|
| CT01 | Criar conta | `POST /contas` válido | `201`, `saldoAtualCentavos` = saldo inicial |
| CT02 | Valor inválido | `POST /transacoes` com `valorCentavos: 0` | `400` com erro no campo `valorCentavos` |
| CT03 | Data futura | `POST /transacoes` com data de amanhã | `400` (RN03) |
| CT04 | Conta de outro usuário | Conta criada com `X-Usuario-Id: 1`, transação enviada com `X-Usuario-Id: 2` | `404` (RN04) |
| CT05 | Header ausente | Qualquer endpoint sem `X-Usuario-Id` | `400` |
| CT06 | Saldo da conta | Saldo inicial 1000, receita 500, despesa 200 | `saldoAtualCentavos` = 1300 |
| CT07 | Gasto atualizado | Orçamento ALIMENTACAO 100000, despesa 25000 | `GET /orcamentos` mostra `gastoCentavos` 25000 e `percentual` 25 |
| CT08 | Receita não conta | Receita 50000 em ALIMENTACAO | Gasto não muda |
| CT09 | Despesa sem orçamento | Despesa em LAZER sem orçamento, depois cria orçamento LAZER | Nenhum alerta. Orçamento recém-criado já mostra o gasto (RN10). |
| CT10 | PROXIMO_DO_TETO | Limite 100000, gasto 53000, despesa 29000 (vai a 82%) | 1 alerta `PROXIMO_DO_TETO` |
| CT11 | TETO_ESTOURADO | Gasto 82000, despesa 25000 (vai a 107%) | 1 alerta `TETO_ESTOURADO` |
| CT12 | Pulo direto | Gasto 70000, despesa 40000 (vai a 110%) | `TETO_ESTOURADO` e `GASTO_ALTO`, sem `PROXIMO_DO_TETO` |
| CT13 | GASTO_ALTO | Limite 100000, despesa única de 30000 | Alerta `GASTO_ALTO` (30% é inclusivo) |
| CT14 | Borda 80% exato | Gasto 50000, despesa 30000 (vai a 80% exatos) | `PROXIMO_DO_TETO` e `GASTO_ALTO` |
| CT15 | Remoção | Remover despesa de 25000 | Gasto cai 25000. Alertas existentes permanecem (RN16). |
| CT16 | Mês pela data | Despesa com data `2026-10-31` lançada em novembro | Soma em `2026-10`, não em `2026-11` (RN09) |
| CT17 | Idempotência | Publicar o mesmo evento 2 vezes pelo painel do RabbitMQ | Gasto soma uma vez só, sem alertas duplicados |
| CT18 | Mensagem inválida | Publicar JSON quebrado na fila | Mensagem vai para `alertas.transacoes.dlq`. Fila segue processando. |
| CT19 | Alertas fora | Parar `alertas-service`, criar 2 despesas, religar | `POST` responde `201` com o serviço parado, fila acumula 2 mensagens e, ao religar, ambas são processadas |
| CT20 | Transações fora | Parar `transacoes-service` | `GET /orcamentos` e `GET /alertas` respondem `200` |
| CT21 | Marcar lido | `PATCH /alertas/{id}/lido` | `204`. Alerta some de `?naoLidos=true`. |
| CT22 | Orçamento duplicado | 2× `POST /orcamentos` com mesma categoria | Segundo responde `409` |

## Roteiro da demonstração

A = Nayan Luiz, B = Guga. Duração-alvo: 10 a 12 minutos. Antes de começar, rode `docker compose down -v && docker compose up -d --build`, para partir de bancos vazios.

Deixe abertos:

- o app;
- o painel do RabbitMQ (aba *Queues*);
- um terminal com `docker compose logs -f alertas-service`.

| # | Quem fala | O que mostrar | Tempo |
|---|---|---|---|
| 1 | A | Tema e problema, diagrama de arquitetura ([03](03-arquitetura.md)) | 1 min |
| 2 | A | Estrutura de pastas e camadas no `transacoes-service`. Controller → Service → Repository. | 1,5 min |
| 3a | A | Comunicação, lado produtor: quando ocorre, quem envia, o que é transmitido ([04](04-comunicacao-eventos.md#resumo-para-a-apresentação)). `RabbitEventPublisher` no código. | 1 min |
| 3b | B | Comunicação, lado consumidor: como o outro responde. `TransacaoEventListener`, idempotência, retry e DLQ. | 1 min |
| 4a | A | SOLID — DIP com `EventPublisher` ([07](07-solid-e-padroes.md)) | 1 min |
| 4b | B | Padrão Strategy + OCP com `RegraAlerta` ([07](07-solid-e-padroes.md)) | 1 min |
| 5 | A + B | **Demo ao vivo** (passos abaixo). A opera o app, B opera terminal e painel do RabbitMQ. | 4 min |
| 6 | A + B | Dificuldades (cada um as suas) e pontos de melhoria | 1,5 min |

### Passos da demo ao vivo

Valores pensados para disparar cada alerta de forma isolada:

1. No app, criar a conta "Nubank" (saldo inicial R$ 2.000,00).
2. Criar o orçamento Alimentação de R$ 1.000,00.
3. Lançar a despesa "Feira" de R$ 250,00 em Alimentação. Orçamento a 25%, nenhum alerta.
4. Lançar a despesa "Mercado" de R$ 280,00. Orçamento a 53%, nenhum alerta.
5. Lançar a despesa "Restaurante" de R$ 290,00. Orçamento a 82% e aparece o alerta **PROXIMO_DO_TETO**.
6. **Derrubar os alertas:** `docker compose stop alertas-service`.
   - No app, a tela Alertas mostra "serviço indisponível" e Transações continua funcionando.
7. Lançar a despesa "Padaria" de R$ 250,00. Responde normalmente.
   - No painel do RabbitMQ, a fila `alertas.transacoes` mostra **1 mensagem pronta**. O painel atualiza as estatísticas a cada 5 s, então espere um pouco antes de mostrar.
8. **Religar:** `docker compose start alertas-service`.
   - No log aparece o evento processado, e a fila volta a 0.
   - No app, orçamento a 107% e alerta **TETO_ESTOURADO**.
9. Lançar a despesa "Churrasco" de R$ 350,00. Alerta **GASTO_ALTO** (35% do limite numa despesa só).
10. Opcional: derrubar o `transacoes-service` e mostrar que Orçamentos e Alertas continuam abrindo.

Plano B: se algo falhar ao vivo, tenha um vídeo curto gravado da demo completa.

## Dificuldades encontradas

_Preencher durante a implementação, para o slide da apresentação._

- **(A)** O Spring Boot 4 usa Jackson 3 (pacote `tools.jackson`). O conversor JSON do RabbitMQ é o `JacksonJsonMessageConverter`, e não o `Jackson2JsonMessageConverter` que aparece na maioria dos tutoriais.
- **(A)** Para testar o produtor antes da fila de B existir, foi preciso criar uma fila temporária ligada a `transacao.*`. O RabbitMQ 4 recusa filas não duráveis, então a fila temporária precisou ser durável.
- **(A)** Com o RabbitMQ parado, o `POST /transacoes` respondia 201, mas demorava cerca de 8 s, por causa da resolução de DNS do host `rabbitmq` dentro do Docker. A correção foi enviar os eventos numa thread separada: o `POST` responde sem esperar o broker.
- **(B)** No Spring Boot 4, a propriedade de retry do listener mudou de `max-attempts` para `max-retries`, que não conta a primeira tentativa. A antiga é ignorada sem erro na subida: o JSON quebrado do CT18 era tentado 4 vezes em vez de 3. O valor certo é `max-retries: 2`.
- **(B)** `ano_mes` é `CHAR(7)` no banco, e o Hibernate com `ddl-auto: validate` espera `VARCHAR` para `String`. Foi preciso `@JdbcTypeCode(SqlTypes.CHAR)` no campo.
- **(B)** Idempotência: gravar `evento_processado` com `save()` e capturar a violação de PK marcaria a transação para rollback. A solução foi `INSERT ... ON CONFLICT DO NOTHING`, que devolve 0 linhas para evento repetido.
- **(B)** O consumidor lê o corpo da mensagem como bytes e converte o JSON ele mesmo. Assim aceita eventos publicados à mão pelo painel, sem `content_type` nem `__TypeId__` (CT17).
-

## Pontos de melhoria

Ver [limitações conhecidas](03-arquitetura.md#limitações-conhecidas-e-melhorias) e complementar com o que surgir na implementação.

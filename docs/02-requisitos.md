# 02 — Requisitos

## Requisitos funcionais

### `transacoes-service`

| ID | Requisito |
|---|---|
| RF01 | Cadastrar conta com nome, tipo (`CORRENTE`, `POUPANCA`, `CARTEIRA`) e saldo inicial. |
| RF02 | Listar as contas do usuário com o saldo atual calculado. |
| RF03 | Registrar transação (receita ou despesa) em uma conta. |
| RF04 | Listar transações do usuário por mês, com filtro opcional por conta e categoria. |
| RF05 | Consultar uma transação pelo id. |
| RF06 | Remover transação. |
| RF07 | Publicar o evento `TRANSACAO_CRIADA` após registrar uma transação. |
| RF08 | Publicar o evento `TRANSACAO_REMOVIDA` após remover uma transação. |

### `alertas-service`

| ID | Requisito |
|---|---|
| RF09 | Cadastrar orçamento mensal (teto) para uma categoria. |
| RF10 | Listar orçamentos com o gasto do mês informado e o percentual usado. |
| RF11 | Alterar o limite e remover um orçamento. |
| RF12 | Consumir os eventos de transação e manter o gasto mensal por usuário, categoria e mês. |
| RF13 | Avaliar as regras de alerta a cada despesa criada e gravar os alertas gerados. |
| RF14 | Listar alertas do usuário, com filtro opcional de não lidos. |
| RF15 | Marcar alerta como lido. |

### App Flutter

| ID | Requisito |
|---|---|
| RF16 | Telas: Contas, Transações (lista do mês + formulário), Orçamentos (com barra de progresso) e Alertas (com indicador de não lidos). |
| RF17 | Quando um serviço estiver fora do ar, o app mostra aviso só nas telas afetadas e as demais continuam funcionando. |

## Regras de negócio

| ID | Regra |
|---|---|
| RN01 | Valores monetários são inteiros em centavos (`long`). O valor de uma transação é sempre maior que zero. A natureza define se é entrada ou saída. |
| RN02 | Descrição da transação é obrigatória, com 1 a 120 caracteres. |
| RN03 | A data da transação não pode ser futura. |
| RN04 | A conta informada deve existir e pertencer ao usuário. Caso contrário, a resposta é 404. |
| RN05 | Nome da conta é obrigatório, com 1 a 60 caracteres. Saldo inicial pode ser zero ou negativo. |
| RN06 | Saldo atual = saldo inicial + soma das receitas − soma das despesas da conta. O saldo pode ficar negativo. |
| RN07 | Existe no máximo um orçamento por usuário e categoria. Uma segunda tentativa retorna 409. |
| RN08 | Limite do orçamento é maior que zero. Não existe orçamento para a categoria `SALARIO`. |
| RN09 | O gasto mensal considera só transações `DESPESA`. O mês é o da **data da transação**, não o do processamento do evento. |
| RN10 | O gasto mensal é atualizado mesmo quando a categoria não tem orçamento. Assim, um orçamento criado no meio do mês já mostra o percentual correto. |
| RN11 | As regras de alerta só são avaliadas para `TRANSACAO_CRIADA` com natureza `DESPESA` e quando existe orçamento para a categoria. |
| RN12 | **PROXIMO_DO_TETO**: gera alerta quando o gasto do mês cruza 80% do limite, ou seja, antes da despesa estava abaixo de 80% e depois fica entre 80% e 100% (inclusive). |
| RN13 | **TETO_ESTOURADO**: gera alerta quando o gasto do mês ultrapassa o limite, ou seja, antes da despesa estava em até 100% e depois fica acima de 100%. |
| RN14 | **GASTO_ALTO**: gera alerta quando uma única despesa vale 30% ou mais do limite da categoria. |
| RN15 | Uma mesma despesa pode gerar mais de um alerta (por exemplo, TETO_ESTOURADO e GASTO_ALTO). |
| RN16 | Remover uma transação `DESPESA` subtrai o valor do gasto mensal, com piso em zero. Remoções não geram nem apagam alertas. |
| RN17 | Se o gasto cair abaixo de um limiar por remoção e cruzar de novo depois, um novo alerta é gerado. |
| RN18 | Cada evento é processado no máximo uma vez, identificado pelo `eventId`. |
| RN19 | A mensagem do alerta é texto em português com valores em reais formatados. Exemplo: "Alimentação passou de 80% do orçamento: R$ 820,00 de R$ 1.000,00." |

## Requisitos não funcionais

| ID | Requisito |
|---|---|
| RNF01 | Cada serviço tem banco PostgreSQL próprio, em container próprio. Nenhum serviço acessa o banco do outro. |
| RNF02 | Cada serviço sobe e atende suas APIs sozinho, mesmo com o outro fora do ar. |
| RNF03 | A comunicação entre os serviços acontece só por eventos no RabbitMQ. Não existe chamada HTTP entre serviços. |
| RNF04 | Exchange e fila são duráveis e as mensagens são persistentes. Um evento não se perde quando o `alertas-service` está fora. |
| RNF05 | O consumo de eventos é idempotente (RN18). |
| RNF06 | Cada serviço tem no mínimo as camadas Controller, Service, Repository e Model. Controllers não contêm regra de negócio nem acessam repositories. |
| RNF07 | Erros HTTP seguem o formato Problem Details (RFC 9457). |
| RNF08 | O ambiente completo sobe com `docker compose up --build`. |
| RNF09 | Publicação e consumo de evento geram log com `eventId`, tipo e `transacaoId`. |
| RNF10 | Services e regras de alerta têm testes unitários. |
| RNF11 | Os dois serviços liberam CORS para a origem do app Flutter Web em desenvolvimento. |
| RNF12 | Cada serviço expõe `GET /actuator/health`. |

## Rastreabilidade com o enunciado

| Item do enunciado | Como é atendido | Onde está documentado |
|---|---|---|
| Mínimo de 2 microsserviços independentes | `transacoes-service` e `alertas-service` | [03](03-arquitetura.md) |
| Banco próprio e isolado | `transacoes-db` e `alertas-db`, containers separados | [06](06-modelo-de-dados.md), [09](09-infra-e-execucao.md) |
| API exposta de forma independente | Portas 8081 e 8082, cada uma com seus endpoints | [05](05-apis.md) |
| Funcionar com o outro serviço fora | Comunicação assíncrona com fila durável e read model local | [03](03-arquitetura.md#resiliência), [04](04-comunicacao-eventos.md) |
| Comunicação clara no código | Pacote `messaging/` em cada serviço | [04](04-comunicacao-eventos.md), [08](08-estrutura-e-convencoes.md) |
| Camadas (apresentação, negócio, dados) | `controllers/`, `services/`, `repositories/`, `models/` | [03](03-arquitetura.md#camadas) |
| 1 princípio SOLID | DIP (`EventPublisher`) e OCP (`RegraAlerta`) | [07](07-solid-e-padroes.md) |
| 1 padrão de projeto | Strategy (regras de alerta) e Observer (publish/subscribe) | [07](07-solid-e-padroes.md) |
| Comunicação real: quando, quem, o quê, como responde | RabbitMQ, exchange `financas.events` | [04](04-comunicacao-eventos.md#resumo-para-a-apresentação) |
| Estrutura de pastas separada por responsabilidade | Um diretório por serviço, com subpastas por camada | [08](08-estrutura-e-convencoes.md) |
| Demonstração funcionando | Roteiro com queda proposital de serviço | [10](10-testes-e-roteiro-demo.md#roteiro-da-demonstração) |
| Dificuldades e pontos de melhoria | Seção a preencher após a implementação e limitações conhecidas | [10](10-testes-e-roteiro-demo.md), [03](03-arquitetura.md#limitações-conhecidas-e-melhorias) |

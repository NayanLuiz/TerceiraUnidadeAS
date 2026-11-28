# 05 — APIs REST

## Convenções comuns

| Item | Convenção |
|---|---|
| Base URL local | `transacoes-service`: `http://localhost:8081` · `alertas-service`: `http://localhost:8082` |
| Formato | JSON (`Content-Type: application/json`) |
| Identificação do usuário | Header **`X-Usuario-Id`** (inteiro) obrigatório em todos os endpoints de negócio. Sem ele a resposta é `400`. |
| Dinheiro | Inteiro em centavos (`valorCentavos`, `limiteCentavos`, ...) |
| Datas | `AAAA-MM-DD`. Mês: `AAAA-MM`. Instantes: ISO-8601 UTC. |
| Enums | Strings em maiúsculas, como `DESPESA` e `ALIMENTACAO` |
| Recurso de outro usuário | Responde `404`, como se não existisse |
| Saúde | `GET /actuator/health` em cada serviço, sem header |

### Formato de erro (RFC 9457 — Problem Details)

```json
{
  "type": "about:blank",
  "title": "Requisição inválida",
  "status": 400,
  "detail": "Um ou mais campos são inválidos.",
  "instance": "/transacoes",
  "erros": [
    { "campo": "valorCentavos", "mensagem": "deve ser maior que zero" }
  ]
}
```

Regras conferidas no service que dizem respeito a um campo (data futura, valor zero) usam o mesmo formato, com `erros`. Assim o app trata do mesmo jeito o erro do Bean Validation e o do service.

| Status | Quando |
|---|---|
| 400 | Validação de campo, header ausente, regra de negócio violada (data futura, categoria `SALARIO` em orçamento) |
| 404 | Recurso não encontrado ou de outro usuário |
| 409 | Conflito: orçamento já existe para a categoria |
| 500 | Erro inesperado. O `detail` é genérico, sem stack trace. |

---

## `transacoes-service` (porta 8081)

### `POST /contas` — cadastrar conta (RF01)

Request:

```json
{ "nome": "Nubank", "tipo": "CORRENTE", "saldoInicialCentavos": 150000 }
```

| Campo | Regra |
|---|---|
| `nome` | obrigatório, 1–60 caracteres |
| `tipo` | `CORRENTE`, `POUPANCA` ou `CARTEIRA` |
| `saldoInicialCentavos` | obrigatório. Pode ser zero ou negativo. |

Resposta `201 Created` com header `Location: /contas/{id}`:

```json
{ "id": 1, "nome": "Nubank", "tipo": "CORRENTE", "saldoInicialCentavos": 150000, "saldoAtualCentavos": 150000 }
```

### `GET /contas` — listar contas com saldo (RF02)

Resposta `200 OK`: lista de objetos no mesmo formato acima, ordenada por nome. `saldoAtualCentavos` segue a RN06.

### `POST /transacoes` — registrar transação (RF03, RF07)

Request:

```json
{
  "contaId": 1,
  "descricao": "Supermercado",
  "valorCentavos": 29000,
  "natureza": "DESPESA",
  "categoria": "ALIMENTACAO",
  "data": "2026-11-28"
}
```

| Campo | Regra |
|---|---|
| `contaId` | obrigatório. A conta deve existir e ser do usuário (RN04), senão `404`. |
| `descricao` | obrigatório, 1–120 caracteres (RN02) |
| `valorCentavos` | obrigatório, > 0 (RN01) |
| `natureza` | `RECEITA` ou `DESPESA` |
| `categoria` | enum de categoria |
| `data` | obrigatório, não pode ser futura (RN03) |

Resposta `201 Created` com header `Location: /transacoes/{id}`:

```json
{
  "id": 42,
  "contaId": 1,
  "descricao": "Supermercado",
  "valorCentavos": 29000,
  "natureza": "DESPESA",
  "categoria": "ALIMENTACAO",
  "data": "2026-11-28",
  "criadaEm": "2026-11-28T14:03:12Z"
}
```

Efeito colateral: publica `TRANSACAO_CRIADA` ([04](04-comunicacao-eventos.md)). A resposta **não** depende do `alertas-service`.

### `GET /transacoes?mes=2026-11&contaId=1&categoria=ALIMENTACAO` — listar (RF04)

| Parâmetro | Obrigatório | Padrão |
|---|---|---|
| `mes` | não | mês atual |
| `contaId` | não | todas as contas |
| `categoria` | não | todas |

Resposta `200 OK`: lista de transações ordenada por `data` desc e, em seguida, `id` desc.

### `GET /transacoes/{id}` — consultar (RF05)

`200 OK` com a transação, ou `404`.

### `DELETE /transacoes/{id}` — remover (RF06, RF08)

`204 No Content`, ou `404`. Efeito colateral: publica `TRANSACAO_REMOVIDA`. Dois DELETE simultâneos da mesma transação: um recebe 204, o outro 404, e só um evento é publicado.

---

## `alertas-service` (porta 8082)

### `POST /orcamentos` — cadastrar orçamento (RF09)

Request:

```json
{ "categoria": "ALIMENTACAO", "limiteCentavos": 100000 }
```

| Campo | Regra |
|---|---|
| `categoria` | obrigatório, diferente de `SALARIO` (RN08), senão `400` |
| `limiteCentavos` | obrigatório, > 0 |

`201 Created` com `Location: /orcamentos/{id}`. Retorna `409` se já existe orçamento do usuário para a categoria (RN07).

### `GET /orcamentos?mes=2026-11` — listar com gasto do mês (RF10)

`mes` é opcional, padrão mês atual. Resposta `200 OK`:

```json
[
  {
    "id": 3,
    "categoria": "ALIMENTACAO",
    "limiteCentavos": 100000,
    "gastoCentavos": 82000,
    "percentual": 82
  }
]
```

- `gastoCentavos` vem da tabela `gasto_mensal`, ou 0 se não houver registro.
- `percentual` é inteiro, arredondado para baixo, e pode passar de 100.

### `PUT /orcamentos/{id}` — alterar limite (RF11)

Request: `{ "limiteCentavos": 120000 }`. Resposta `200 OK` com o orçamento, ou `404`. A alteração não gera nem apaga alertas.

### `DELETE /orcamentos/{id}` — remover (RF11)

`204 No Content`, ou `404`. Gasto mensal e alertas já gerados são mantidos.

### `GET /alertas?naoLidos=true` — listar alertas (RF14)

`naoLidos` é opcional, padrão `false` (lista todos). Resposta `200 OK`, ordenada por `criadoEm` desc:

```json
[
  {
    "id": 10,
    "tipo": "PROXIMO_DO_TETO",
    "categoria": "ALIMENTACAO",
    "anoMes": "2026-11",
    "mensagem": "Alimentação passou de 80% do orçamento: R$ 820,00 de R$ 1.000,00.",
    "transacaoId": 42,
    "lido": false,
    "criadoEm": "2026-11-28T14:03:13Z"
  }
]
```

`tipo` pode ser `PROXIMO_DO_TETO`, `TETO_ESTOURADO` ou `GASTO_ALTO`.

### `PATCH /alertas/{id}/lido` — marcar como lido (RF15)

`204 No Content`, ou `404`. É idempotente: marcar de novo não dá erro.

---

## Exemplos com curl

```bash
# conta
curl -s -X POST localhost:8081/contas -H 'X-Usuario-Id: 1' -H 'Content-Type: application/json' \
  -d '{"nome":"Nubank","tipo":"CORRENTE","saldoInicialCentavos":150000}'

# orçamento
curl -s -X POST localhost:8082/orcamentos -H 'X-Usuario-Id: 1' -H 'Content-Type: application/json' \
  -d '{"categoria":"ALIMENTACAO","limiteCentavos":100000}'

# despesa
curl -s -X POST localhost:8081/transacoes -H 'X-Usuario-Id: 1' -H 'Content-Type: application/json' \
  -d '{"contaId":1,"descricao":"Supermercado","valorCentavos":29000,"natureza":"DESPESA","categoria":"ALIMENTACAO","data":"2026-11-28"}'

# alertas não lidos
curl -s 'localhost:8082/alertas?naoLidos=true' -H 'X-Usuario-Id: 1'
```

Na implementação, manter também um arquivo `requests.http` em cada serviço, para rodar pelo VS Code (extensão REST Client) ou IntelliJ.

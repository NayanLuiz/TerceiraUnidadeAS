#!/usr/bin/env bash
# Casos de teste de aceitação CT01–CT06 do transacoes-service (docs/10-testes-e-roteiro-demo.md).
#
# Uso, com o ambiente de pé (docker compose up -d --build):
#   ./infra/ct-transacoes.sh                         # contra http://localhost:8081
#   BASE=http://outro-host:8081 ./infra/ct-transacoes.sh
#
# Cada execução cria uma conta nova, então o script pode rodar várias vezes sem zerar os bancos.
# Precisa de curl e jq. Sai com código 1 se algum caso falhar.

set -uo pipefail

BASE="${BASE:-http://localhost:8081}"
# "Hoje" e "amanhã" no fuso do serviço (RN03 usa America/Sao_Paulo, ver docker-compose.yml).
HOJE="$(TZ=America/Sao_Paulo date +%F)"
AMANHA="$(TZ=America/Sao_Paulo date -d tomorrow +%F)"

falhas=0
STATUS=""
CORPO=""

# requisicao METODO CAMINHO USUARIO [JSON]. USUARIO vazio = sem o header X-Usuario-Id.
requisicao() {
  local metodo="$1" caminho="$2" usuario="$3" json="${4:-}"
  local args=(-s -o /tmp/ct-corpo.$$ -w '%{http_code}' -X "$metodo" "$BASE$caminho")
  [[ -n "$usuario" ]] && args+=(-H "X-Usuario-Id: $usuario")
  [[ -n "$json" ]] && args+=(-H 'Content-Type: application/json' -d "$json")
  STATUS="$(curl "${args[@]}")"
  CORPO="$(cat /tmp/ct-corpo.$$ 2>/dev/null)"
  rm -f /tmp/ct-corpo.$$
}

# confere ID DESCRICAO CONDICAO_BASH
confere() {
  local id="$1" descricao="$2"; shift 2
  if "$@"; then
    printf 'PASSOU  %s  %s\n' "$id" "$descricao"
  else
    printf 'FALHOU  %s  %s\n        status=%s corpo=%s\n' "$id" "$descricao" "$STATUS" "$CORPO"
    falhas=$((falhas + 1))
  fi
}

transacao() { # transacao CONTA_ID VALOR NATUREZA CATEGORIA DATA
  printf '{"contaId":%s,"descricao":"CT","valorCentavos":%s,"natureza":"%s","categoria":"%s","data":"%s"}' "$@"
}

saldo_atual() { # saldo_atual USUARIO CONTA_ID
  requisicao GET /contas "$1"
  jq -r --argjson id "$2" '.[] | select(.id == $id) | .saldoAtualCentavos' <<<"$CORPO"
}

requisicao GET /actuator/health ""
if [[ "$STATUS" != 200 ]]; then
  echo "transacoes-service fora do ar em $BASE (status $STATUS). Rode: docker compose up -d --build"
  exit 1
fi

echo "transacoes-service em $BASE, hoje = $HOJE"
echo

# CT01 — criar conta: 201 e saldo atual igual ao inicial.
requisicao POST /contas 1 "{\"nome\":\"CT $(date +%s)\",\"tipo\":\"CORRENTE\",\"saldoInicialCentavos\":1000}"
CONTA="$(jq -r '.id // empty' <<<"$CORPO" 2>/dev/null)"
confere CT01 "POST /contas responde 201 com saldoAtualCentavos = saldo inicial" \
  test "$STATUS" = 201 -a "$(jq -r .saldoAtualCentavos <<<"$CORPO" 2>/dev/null)" = 1000
if [[ -z "$CONTA" ]]; then
  echo "Sem conta criada, os outros casos não podem rodar."
  exit 1
fi

# CT02 — valor zero: 400 com erro no campo valorCentavos.
requisicao POST /transacoes 1 "$(transacao "$CONTA" 0 DESPESA OUTROS "$HOJE")"
confere CT02 "valorCentavos 0 responde 400 com erro no campo valorCentavos" \
  test "$STATUS" = 400 -a "$(jq -r '[.erros[]?.campo] | index("valorCentavos") != null' <<<"$CORPO" 2>/dev/null)" = true

# CT03 — data de amanhã: 400 (RN03).
requisicao POST /transacoes 1 "$(transacao "$CONTA" 100 DESPESA OUTROS "$AMANHA")"
confere CT03 "data de amanhã ($AMANHA) responde 400" test "$STATUS" = 400

# CT04 — conta do usuário 1 usada pelo usuário 2: 404 (RN04).
requisicao POST /transacoes 2 "$(transacao "$CONTA" 100 DESPESA OUTROS "$HOJE")"
confere CT04 "conta de outro usuário responde 404" test "$STATUS" = 404

# CT05 — sem X-Usuario-Id: 400 em todos os endpoints.
ct05_ok=true
for rota in "GET /contas" "POST /contas" "GET /transacoes" "POST /transacoes" "GET /transacoes/1" "DELETE /transacoes/1"; do
  requisicao ${rota% *} ${rota#* } "" '{}'
  [[ "$STATUS" == 400 ]] || { ct05_ok=false; echo "        $rota sem header respondeu $STATUS"; }
done
confere CT05 "endpoints sem X-Usuario-Id respondem 400" $ct05_ok

# CT06 — saldo inicial 1000, receita 500, despesa 200: saldo atual 1300.
requisicao POST /transacoes 1 "$(transacao "$CONTA" 500 RECEITA SALARIO "$HOJE")"
receita=$STATUS
requisicao POST /transacoes 1 "$(transacao "$CONTA" 200 DESPESA OUTROS "$HOJE")"
despesa=$STATUS
saldo="$(saldo_atual 1 "$CONTA")"
confere CT06 "receita 500 + despesa 200 deixam saldoAtualCentavos = 1300 (POSTs: $receita, $despesa; saldo: $saldo)" \
  test "$receita" = 201 -a "$despesa" = 201 -a "$saldo" = 1300

echo
if ((falhas)); then
  echo "$falhas caso(s) falharam."
  exit 1
fi
echo "CT01–CT06: todos passaram."

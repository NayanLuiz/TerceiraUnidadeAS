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

for programa in curl jq; do
  command -v "$programa" >/dev/null || { echo "Este script precisa do $programa instalado."; exit 1; }
done

BASE="${BASE:-http://localhost:8081}"
# "Hoje" e "amanhã" no fuso do serviço (RN03 usa America/Sao_Paulo, ver docker-compose.yml).
# `date -d` é do GNU date (Linux, Git Bash). `date -v` é do BSD date (macOS).
HOJE="$(TZ=America/Sao_Paulo date +%F)"
AMANHA="$(TZ=America/Sao_Paulo date -d tomorrow +%F 2>/dev/null || TZ=America/Sao_Paulo date -v+1d +%F 2>/dev/null)"
if [[ -z "$AMANHA" ]]; then
  # Sem a data de amanhã, o CT03 mandaria "data": "" e passaria pelo motivo errado.
  echo "Não foi possível calcular a data de amanhã com o comando date deste sistema."
  exit 1
fi

CORPO_TMP="$(mktemp)"
trap 'rm -f "$CORPO_TMP"' EXIT

falhas=0
STATUS=""
CORPO=""

# requisicao METODO CAMINHO USUARIO [JSON]. USUARIO vazio = sem o header X-Usuario-Id.
requisicao() {
  local metodo="$1" caminho="$2" usuario="$3" json="${4:-}"
  local args=(-s --max-time 10 -o "$CORPO_TMP" -w '%{http_code}' -X "$metodo" "$BASE$caminho")
  [[ -n "$usuario" ]] && args+=(-H "X-Usuario-Id: $usuario")
  [[ -n "$json" ]] && args+=(-H 'Content-Type: application/json' -d "$json")
  : >"$CORPO_TMP"
  STATUS="$(curl "${args[@]}")"
  CORPO="$(cat "$CORPO_TMP")"
}

# campo FILTRO_JQ: aplica o filtro ao corpo da última resposta. Corpo que não é JSON vira "".
campo() {
  jq -r "$1" <<<"$CORPO" 2>/dev/null
}

# confere ID DESCRICAO OK, com OK = true ou false.
confere() {
  local id="$1" descricao="$2" ok="$3"
  if [[ "$ok" == true ]]; then
    printf 'PASSOU  %s  %s\n' "$id" "$descricao"
  else
    printf 'FALHOU  %s  %s\n        status=%s corpo=%s\n' "$id" "$descricao" "$STATUS" "$CORPO"
    falhas=$((falhas + 1))
  fi
}

transacao() { # transacao CONTA_ID VALOR NATUREZA CATEGORIA DATA
  printf '{"contaId":%s,"descricao":"CT","valorCentavos":%s,"natureza":"%s","categoria":"%s","data":"%s"}' "$@"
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
CONTA="$(campo '.id // empty')"
confere CT01 "POST /contas responde 201 com saldoAtualCentavos = saldo inicial" \
  "$([[ "$STATUS" == 201 && "$(campo .saldoAtualCentavos)" == 1000 ]] && echo true || echo false)"
if [[ -z "$CONTA" ]]; then
  echo "Sem conta criada, os outros casos não podem rodar."
  exit 1
fi

# CT02 — valor zero: 400 com erro no campo valorCentavos.
requisicao POST /transacoes 1 "$(transacao "$CONTA" 0 DESPESA OUTROS "$HOJE")"
confere CT02 "valorCentavos 0 responde 400 com erro no campo valorCentavos" \
  "$([[ "$STATUS" == 400 && "$(campo '[.erros[]?.campo] | index("valorCentavos") != null')" == true ]] && echo true || echo false)"

# CT03 — data de amanhã: 400 pelo motivo certo (RN03), não por outra validação.
requisicao POST /transacoes 1 "$(transacao "$CONTA" 100 DESPESA OUTROS "$AMANHA")"
confere CT03 "data de amanhã ($AMANHA) responde 400 com \"data: não pode ser futura\"" \
  "$([[ "$STATUS" == 400 && "$(campo '[.erros[]? | select(.campo == "data") | .mensagem] | index("não pode ser futura") != null')" == true ]] && echo true || echo false)"

# CT04 — conta do usuário 1 usada pelo usuário 2: 404 da conta, não de rota inexistente (RN04).
requisicao POST /transacoes 2 "$(transacao "$CONTA" 100 DESPESA OUTROS "$HOJE")"
confere CT04 "conta de outro usuário responde 404 \"Conta não encontrada.\"" \
  "$([[ "$STATUS" == 404 && "$(campo .detail)" == "Conta não encontrada." ]] && echo true || echo false)"

# CT05 — sem X-Usuario-Id: 400 em todos os endpoints.
ct05_ok=true
for rota in "GET /contas" "POST /contas" "GET /transacoes" "POST /transacoes" "GET /transacoes/1" "DELETE /transacoes/1"; do
  requisicao "${rota% *}" "${rota#* }" "" '{}'
  [[ "$STATUS" == 400 ]] || { ct05_ok=false; echo "        $rota sem header respondeu $STATUS"; }
done
confere CT05 "endpoints sem X-Usuario-Id respondem 400" "$ct05_ok"

# CT06 — saldo inicial 1000, receita 500, despesa 200: saldo atual 1300.
requisicao POST /transacoes 1 "$(transacao "$CONTA" 500 RECEITA SALARIO "$HOJE")"
receita=$STATUS
requisicao POST /transacoes 1 "$(transacao "$CONTA" 200 DESPESA OUTROS "$HOJE")"
despesa=$STATUS
requisicao GET /contas 1
saldo="$(campo ".[] | select(.id == $CONTA) | .saldoAtualCentavos")"
confere CT06 "receita 500 + despesa 200 deixam saldoAtualCentavos = 1300 (POSTs: $receita, $despesa; saldo: $saldo)" \
  "$([[ "$receita" == 201 && "$despesa" == 201 && "$saldo" == 1300 ]] && echo true || echo false)"

echo
if ((falhas)); then
  echo "$falhas caso(s) falharam."
  exit 1
fi
echo "CT01–CT06: todos passaram."

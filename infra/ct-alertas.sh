#!/usr/bin/env bash
# Casos de teste de aceitação do alertas-service: CT05 (lado alertas), CT07–CT18, CT21 e CT22
# (docs/10-testes-e-roteiro-demo.md). CT19 e CT20 derrubam serviços e ficam para o ensaio da demo.
#
# Uso, com o ambiente de pé (docker compose up -d --build):
#   ./infra/ct-alertas.sh
#   TRANSACOES=http://host:8081 ALERTAS=http://host:8082 RABBIT=http://host:15672 ./infra/ct-alertas.sh
#
# Cada execução usa um X-Usuario-Id novo, então o script pode rodar várias vezes sem zerar os bancos.
# As despesas passam pelo transacoes-service de verdade (ponta a ponta). CT17 e CT18 publicam direto no
# exchange pela API HTTP do painel do RabbitMQ, como se faria à mão pelo painel.
# Precisa de curl e jq. Sai com código 1 se algum caso falhar.

set -uo pipefail

for programa in curl jq; do
  command -v "$programa" >/dev/null || { echo "Este script precisa do $programa instalado."; exit 1; }
done

TRANSACOES="${TRANSACOES:-http://localhost:8081}"
ALERTAS="${ALERTAS:-http://localhost:8082}"
RABBIT="${RABBIT:-http://localhost:15672}"
RABBIT_AUTH="${RABBIT_AUTH:-financas:financas}"
ESPERA_MAX="${ESPERA_MAX:-20}"   # segundos esperando o consumidor processar um evento

# "Hoje" no fuso dos serviços (docker-compose.yml). Mês anterior para o CT16 (RN09).
HOJE="$(TZ=America/Sao_Paulo date +%F)"
MES="${HOJE:0:7}"
PRIMEIRO_DIA="${MES}-01"
FIM_MES_ANTERIOR="$(date -d "$PRIMEIRO_DIA -1 day" +%F 2>/dev/null \
  || date -j -v-1d -f %F "$PRIMEIRO_DIA" +%F 2>/dev/null)"
if [[ -z "$FIM_MES_ANTERIOR" ]]; then
  echo "Não foi possível calcular o último dia do mês anterior com o comando date deste sistema."
  exit 1
fi
MES_ANTERIOR="${FIM_MES_ANTERIOR:0:7}"

# Usuário novo a cada execução: nada do que ficou de execuções anteriores interfere.
USUARIO="$(( $(date +%s) * 100 + RANDOM % 100 ))"

CORPO_TMP="$(mktemp)"
trap 'rm -f "$CORPO_TMP"' EXIT

falhas=0
STATUS=""
CORPO=""

# requisicao METODO URL USUARIO [JSON]. USUARIO vazio = sem o header X-Usuario-Id.
requisicao() {
  local metodo="$1" url="$2" usuario="$3" json="${4:-}"
  local args=(-s --max-time 10 -o "$CORPO_TMP" -w '%{http_code}' -X "$metodo" "$url")
  [[ -n "$usuario" ]] && args+=(-H "X-Usuario-Id: $usuario")
  [[ -n "$json" ]] && args+=(-H 'Content-Type: application/json' -d "$json")
  : >"$CORPO_TMP"
  STATUS="$(curl "${args[@]}")"
  CORPO="$(cat "$CORPO_TMP")"
}

campo() {
  jq -r "$1" <<<"$CORPO" 2>/dev/null
}

confere() {
  local id="$1" descricao="$2" ok="$3"
  if [[ "$ok" == true ]]; then
    printf 'PASSOU  %s  %s\n' "$id" "$descricao"
  else
    printf 'FALHOU  %s  %s\n        status=%s corpo=%s\n' "$id" "$descricao" "$STATUS" "$CORPO"
    falhas=$((falhas + 1))
  fi
}


uuid() {
  { uuidgen 2>/dev/null || cat /proc/sys/kernel/random/uuid; } | tr 'A-Z' 'a-z'
}

orcamento() { # orcamento CATEGORIA LIMITE → STATUS
  requisicao POST "$ALERTAS/orcamentos" "$USUARIO" "{\"categoria\":\"$1\",\"limiteCentavos\":$2}"
}

TID=""
transacao() { # transacao NATUREZA CATEGORIA VALOR [DATA] → TID
  local json
  json="$(printf '{"contaId":%s,"descricao":"CT %s","valorCentavos":%s,"natureza":"%s","categoria":"%s","data":"%s"}' \
    "$CONTA" "$2" "$3" "$1" "$2" "${4:-$HOJE}")"
  requisicao POST "$TRANSACOES/transacoes" "$USUARIO" "$json"
  TID="$(campo '.id // empty')"
  [[ "$STATUS" == 201 ]] || echo "        POST /transacoes respondeu $STATUS: $CORPO"
}
despesa() { transacao DESPESA "$@"; }

GASTO=""
# espera_gasto CATEGORIA VALOR [MES]: espera o gasto do orçamento chegar ao valor. Os alertas saem na
# mesma transação de banco do gasto, então depois disto eles já estão visíveis.
espera_gasto() {
  local categoria="$1" esperado="$2" mes="${3:-$MES}" fim=$((SECONDS + ESPERA_MAX))
  while :; do
    requisicao GET "$ALERTAS/orcamentos?mes=$mes" "$USUARIO"
    GASTO="$(campo ".[] | select(.categoria == \"$categoria\") | .gastoCentavos")"
    [[ "$GASTO" == "$esperado" ]] && return 0
    ((SECONDS >= fim)) && return 1
    sleep 0.5
  done
}

# alertas_de TRANSACAO_ID: tipos dos alertas da transação, em ordem alfabética, separados por vírgula.
alertas_de() {
  requisicao GET "$ALERTAS/alertas" "$USUARIO"
  campo "[.[] | select(.transacaoId == $1) | .tipo] | sort | join(\",\")"
}

publicar() { # publicar PAYLOAD (texto cru) no exchange financas.events, routing key transacao.criada
  local corpo
  corpo="$(jq -n --arg p "$1" \
    '{routing_key: "transacao.criada", properties: {content_type: "application/json", delivery_mode: 2},
      payload: $p, payload_encoding: "string"}')"
  curl -s --max-time 10 -u "$RABBIT_AUTH" -H 'Content-Type: application/json' \
    -X POST "$RABBIT/api/exchanges/%2F/financas.events/publish" -d "$corpo" | jq -r '.routed'
}

evento() { # evento EVENT_ID CATEGORIA VALOR → JSON do contrato (docs/04)
  jq -cn --arg id "$1" --arg cat "$2" --argjson v "$3" --argjson u "$USUARIO" --arg d "$HOJE" \
    '{eventId: $id, tipo: "TRANSACAO_CRIADA", versao: 1, ocorridoEm: "2026-11-28T14:03:12Z",
      transacaoId: 900000001, usuarioId: $u, descricao: "Evento do CT", categoria: $cat,
      natureza: "DESPESA", valorCentavos: $v, data: $d}'
}

mensagens_dlq() {
  curl -s --max-time 10 -u "$RABBIT_AUTH" "$RABBIT/api/queues/%2F/alertas.transacoes.dlq" | jq -r '.messages // 0'
}

# ---------------------------------------------------------------------------------------------------

for par in "transacoes-service $TRANSACOES" "alertas-service $ALERTAS"; do
  requisicao GET "${par#* }/actuator/health" ""
  if [[ "$STATUS" != 200 ]]; then
    echo "${par% *} fora do ar em ${par#* } (status $STATUS). Rode: docker compose up -d --build"
    exit 1
  fi
done
if [[ "$(curl -s -o /dev/null -w '%{http_code}' -u "$RABBIT_AUTH" "$RABBIT/api/overview")" != 200 ]]; then
  echo "Painel do RabbitMQ fora do ar em $RABBIT ou credenciais erradas."
  exit 1
fi

echo "usuário $USUARIO, hoje = $HOJE, mês anterior = $MES_ANTERIOR"
echo

requisicao POST "$TRANSACOES/contas" "$USUARIO" '{"nome":"CT alertas","tipo":"CORRENTE","saldoInicialCentavos":0}'
CONTA="$(campo '.id // empty')"
if [[ -z "$CONTA" ]]; then
  echo "Não foi possível criar a conta no transacoes-service (status $STATUS)."
  exit 1
fi

# CT05 — sem X-Usuario-Id: 400 em todos os endpoints do alertas-service.
ct05_ok=true
for rota in "GET /orcamentos" "POST /orcamentos" "PUT /orcamentos/1" "DELETE /orcamentos/1" \
            "GET /alertas" "PATCH /alertas/1/lido"; do
  requisicao "${rota% *}" "$ALERTAS${rota#* }" "" '{}'
  [[ "$STATUS" == 400 ]] || { ct05_ok=false; echo "        $rota sem header respondeu $STATUS"; }
done
confere CT05 "endpoints do alertas-service sem X-Usuario-Id respondem 400" "$ct05_ok"

# CT22 — orçamento duplicado: 409. Também confere RN08 (SALARIO: 400).
orcamento ALIMENTACAO 100000; primeiro=$STATUS
orcamento ALIMENTACAO 100000; segundo=$STATUS
orcamento SALARIO 100000; salario=$STATUS
confere CT22 "segundo orçamento em ALIMENTACAO responde 409 (respostas: $primeiro, $segundo; SALARIO: $salario)" \
  "$([[ "$primeiro" == 201 && "$segundo" == 409 && "$salario" == 400 ]] && echo true || echo false)"

# CT07 — despesa de 25000 com limite 100000: gasto 25000, percentual 25, nenhum alerta.
despesa ALIMENTACAO 25000; t07=$TID
espera_gasto ALIMENTACAO 25000; ct07_gasto=$?
percentual="$(campo '.[] | select(.categoria == "ALIMENTACAO") | .percentual')"
confere CT07 "despesa 25000 deixa gastoCentavos 25000 e percentual 25 (gasto: $GASTO, percentual: $percentual)" \
  "$([[ $ct07_gasto == 0 && "$percentual" == 25 && -z "$(alertas_de "$t07")" ]] && echo true || echo false)"

# CT08 — receita de 50000 não conta. Depois dela, uma despesa de 28000 tem que levar o gasto a 53000.
transacao RECEITA ALIMENTACAO 50000
despesa ALIMENTACAO 28000
espera_gasto ALIMENTACAO 53000
confere CT08 "receita 50000 em ALIMENTACAO não muda o gasto (gasto após receita + despesa 28000: $GASTO)" \
  "$([[ "$GASTO" == 53000 ]] && echo true || echo false)"

# CT10 — de 53% para 82%: um alerta PROXIMO_DO_TETO.
despesa ALIMENTACAO 29000; t10=$TID
espera_gasto ALIMENTACAO 82000
a10="$(alertas_de "$t10")"
confere CT10 "despesa 29000 leva a 82% e gera só PROXIMO_DO_TETO (alertas: ${a10:-nenhum})" \
  "$([[ "$GASTO" == 82000 && "$a10" == PROXIMO_DO_TETO ]] && echo true || echo false)"
requisicao GET "$ALERTAS/alertas" "$USUARIO" # alertas_de roda em subshell e não atualiza CORPO
mensagem="$(campo "[.[] | select(.transacaoId == $t10)][0].mensagem")"
confere RN19 "mensagem do alerta em português com reais: \"$mensagem\"" \
  "$([[ "$mensagem" == "Alimentação passou de 80% do orçamento: R\$ 820,00 de R\$ 1.000,00." ]] && echo true || echo false)"

# CT11 — de 82% para 107%: um alerta TETO_ESTOURADO.
despesa ALIMENTACAO 25000; t11=$TID
espera_gasto ALIMENTACAO 107000
a11="$(alertas_de "$t11")"
confere CT11 "despesa 25000 leva a 107% e gera só TETO_ESTOURADO (alertas: ${a11:-nenhum})" \
  "$([[ "$GASTO" == 107000 && "$a11" == TETO_ESTOURADO ]] && echo true || echo false)"

# CT15 — remover a despesa de 25000: gasto volta a 82000 e os alertas continuam lá (RN16).
requisicao DELETE "$TRANSACOES/transacoes/$t11" "$USUARIO"; remocao=$STATUS
espera_gasto ALIMENTACAO 82000
a15="$(alertas_de "$t11")"
confere CT15 "remover a despesa de 25000 baixa o gasto para 82000 e mantém o alerta (DELETE: $remocao, gasto: $GASTO, alertas: ${a15:-nenhum})" \
  "$([[ "$remocao" == 204 && "$GASTO" == 82000 && "$a15" == TETO_ESTOURADO ]] && echo true || echo false)"

# CT12 — pulo direto de 70% para 110%: TETO_ESTOURADO e GASTO_ALTO, sem PROXIMO_DO_TETO.
orcamento MORADIA 100000
for valor in 20000 20000 20000 10000; do despesa MORADIA "$valor"; done
espera_gasto MORADIA 70000
despesa MORADIA 40000; t12=$TID
espera_gasto MORADIA 110000
a12="$(alertas_de "$t12")"
confere CT12 "de 70% para 110% gera GASTO_ALTO e TETO_ESTOURADO (alertas: ${a12:-nenhum})" \
  "$([[ "$GASTO" == 110000 && "$a12" == GASTO_ALTO,TETO_ESTOURADO ]] && echo true || echo false)"

# CT13 — despesa única de 30% do limite: GASTO_ALTO (inclusivo).
orcamento SAUDE 100000
despesa SAUDE 30000; t13=$TID
espera_gasto SAUDE 30000
a13="$(alertas_de "$t13")"
confere CT13 "despesa única de 30000 gera só GASTO_ALTO (alertas: ${a13:-nenhum})" \
  "$([[ "$a13" == GASTO_ALTO ]] && echo true || echo false)"

# CT14 — de 50% para 80% exatos com uma despesa de 30%: PROXIMO_DO_TETO e GASTO_ALTO.
orcamento TRANSPORTE 100000
despesa TRANSPORTE 25000
despesa TRANSPORTE 25000
espera_gasto TRANSPORTE 50000
despesa TRANSPORTE 30000; t14=$TID
espera_gasto TRANSPORTE 80000
a14="$(alertas_de "$t14")"
confere CT14 "de 50% para 80% exatos gera GASTO_ALTO e PROXIMO_DO_TETO (alertas: ${a14:-nenhum})" \
  "$([[ "$GASTO" == 80000 && "$a14" == GASTO_ALTO,PROXIMO_DO_TETO ]] && echo true || echo false)"

# CT09 — despesa em LAZER sem orçamento: nenhum alerta, e o orçamento criado depois já mostra o gasto (RN10).
# O orçamento só pode ser criado depois que o evento da despesa foi consumido; senão as regras rodam com
# ele e os alertas saem (corretamente). Marcador: 1 centavo em ALIMENTACAO, que vem depois na fila.
despesa LAZER 90000; t09=$TID
despesa ALIMENTACAO 1
espera_gasto ALIMENTACAO 82001
orcamento LAZER 100000; criado=$STATUS
espera_gasto LAZER 90000
a09="$(alertas_de "$t09")"
confere CT09 "despesa sem orçamento não gera alerta e o orçamento novo já mostra 90000 (POST: $criado, gasto: $GASTO, alertas: ${a09:-nenhum})" \
  "$([[ "$criado" == 201 && "$GASTO" == 90000 && -z "$a09" ]] && echo true || echo false)"

# CT16 — despesa com data do mês anterior soma lá, não no mês atual (RN09).
orcamento EDUCACAO 100000
despesa EDUCACAO 12000 "$FIM_MES_ANTERIOR"
espera_gasto EDUCACAO 12000 "$MES_ANTERIOR"; anterior=$GASTO
espera_gasto EDUCACAO 0 "$MES"; atual=$GASTO
confere CT16 "despesa de $FIM_MES_ANTERIOR soma em $MES_ANTERIOR ($anterior) e não em $MES ($atual)" \
  "$([[ "$anterior" == 12000 && "$atual" == 0 ]] && echo true || echo false)"

# CT17 — mesmo evento publicado duas vezes: soma uma vez só. Um terceiro evento serve de marcador:
# a fila tem consumidor único, então quando ele aparece no gasto os dois anteriores já passaram.
orcamento OUTROS 10000000
repetido="$(uuid)"
r1="$(publicar "$(evento "$repetido" OUTROS 5000)")"
r2="$(publicar "$(evento "$repetido" OUTROS 5000)")"
r3="$(publicar "$(evento "$(uuid)" OUTROS 1)")"
espera_gasto OUTROS 5001
confere CT17 "evento duplicado soma uma vez só (roteado: $r1/$r2/$r3, gasto esperado 5001: $GASTO)" \
  "$([[ "$r1$r2$r3" == truetruetrue && "$GASTO" == 5001 ]] && echo true || echo false)"

# CT18 — JSON quebrado vai para a DLQ depois das tentativas, e a fila segue processando.
dlq_antes="$(mensagens_dlq)"
publicar '{"eventId": quebrado' >/dev/null
fim=$((SECONDS + ESPERA_MAX))
until (( $(mensagens_dlq) > dlq_antes )) || ((SECONDS >= fim)); do sleep 1; done
dlq_depois="$(mensagens_dlq)"
publicar "$(evento "$(uuid)" OUTROS 1)" >/dev/null
espera_gasto OUTROS 5002
confere CT18 "JSON quebrado vai para alertas.transacoes.dlq ($dlq_antes → $dlq_depois) e o evento seguinte é processado (gasto: $GASTO)" \
  "$([[ "$dlq_depois" -gt "$dlq_antes" && "$GASTO" == 5002 ]] && echo true || echo false)"

# CT21 — marcar como lido: 204, some de ?naoLidos=true, e marcar de novo continua 204.
requisicao GET "$ALERTAS/alertas" "$USUARIO"
alerta="$(campo "[.[] | select(.transacaoId == $t10)][0].id // empty")"
requisicao PATCH "$ALERTAS/alertas/$alerta/lido" "$USUARIO"; p1=$STATUS
requisicao PATCH "$ALERTAS/alertas/$alerta/lido" "$USUARIO"; p2=$STATUS
requisicao GET "$ALERTAS/alertas?naoLidos=true" "$USUARIO"
ainda="$(campo "[.[] | select(.id == ${alerta:-0})] | length")"
requisicao PATCH "$ALERTAS/alertas/$alerta/lido" "$((USUARIO + 1))"; outro=$STATUS
confere CT21 "PATCH /alertas/$alerta/lido responde 204 duas vezes e o alerta some dos não lidos (PATCH: $p1, $p2; outro usuário: $outro)" \
  "$([[ -n "$alerta" && "$p1" == 204 && "$p2" == 204 && "$ainda" == 0 && "$outro" == 404 ]] && echo true || echo false)"

echo
if ((falhas)); then
  echo "$falhas caso(s) falharam."
  exit 1
fi
echo "CT05, CT07–CT18, CT21 e CT22 (alertas): todos passaram."

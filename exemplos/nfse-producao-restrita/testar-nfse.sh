#!/usr/bin/env bash
# Kit de teste NFS-e em Producao Restrita: XML -> emissao -> consulta ->
# cancelamento -> consulta do evento. Sem certificado/senha aqui: a app
# local assina e transmite (mTLS) com o A1 configurado no servidor.
# Uso: ./testar-nfse.sh              pede confirmacao antes de emitir/cancelar
#      ./testar-nfse.sh --sim        sem confirmacao
#      ./testar-nfse.sh --sem-cancelar
#      CHAVE_ACESSO=<50 posicoes> ./testar-nfse.sh   pula emissao, so consulta/cancela
set -euo pipefail
BASE="${BASE_URL:-http://localhost:8080}"
DIR="$(cd "$(dirname "$0")" && pwd)"
PAYLOAD_EMISSAO="${PAYLOAD_EMISSAO:-$DIR/payload-emissao.json}"
PAYLOAD_CANCELAMENTO="${PAYLOAD_CANCELAMENTO:-$DIR/payload-cancelamento.json}"
CHAVE="${CHAVE_ACESSO:-}"
STAMP="$(date +%Y%m%d-%H%M%S)"
OUT="$DIR/resultado-$STAMP"; mkdir -p "$OUT"
SIM=0; CANCELAR=1
for arg in "$@"; do
  case "$arg" in
    --sim) SIM=1 ;;
    --sem-cancelar) CANCELAR=0 ;;
    *) echo "Uso: $0 [--sim] [--sem-cancelar]"; exit 1 ;;
  esac
done

json_get() { python3 -c "import json,sys; d=json.load(open(sys.argv[1])); print(d.get(sys.argv[2],'') or '')" "$1" "$2" 2>/dev/null || true; }
confirmar() {
  [ "$SIM" = "1" ] && return 0
  read -r -p "$1 [s/N] " ok
  case "$ok" in s|S|sim|Sim) return 0 ;; *) return 1 ;; esac
}

if [ -z "$CHAVE" ]; then
  echo "== 1/5 XML_ONLY (nao transmite) =="
  code=$(curl -s -o "$OUT/01-xml.json" -w '%{http_code}' -X POST "$BASE/api/v1/nfse/xml" \
    -H 'Content-Type: application/json' -d @"$PAYLOAD_EMISSAO") || { echo "App nao respondeu em $BASE"; exit 1; }
  echo "HTTP $code status=$(json_get "$OUT/01-xml.json" status) layout=$(json_get "$OUT/01-xml.json" layoutVersion) ambiente=$(json_get "$OUT/01-xml.json" ambiente)"
  [ "$(json_get "$OUT/01-xml.json" status)" = "XML_GERADO" ] || { echo "Parou: XML nao gerou. Veja $OUT/01-xml.json"; exit 1; }

  confirmar "Emitir agora na Sefin em PRODUCAO RESTRITA (homologacao)?" \
    || { echo "Nao emitiu. XML salvo em $OUT"; exit 0; }

  echo "== 2/5 Emissao (assina + transmite) =="
  code=$(curl -s -o "$OUT/02-emissao.json" -w '%{http_code}' -X POST "$BASE/api/v1/nfse/emissoes" \
    -H 'Content-Type: application/json' -H "Idempotency-Key: teste-pr-$STAMP" -d @"$PAYLOAD_EMISSAO")
  status=$(json_get "$OUT/02-emissao.json" status); CHAVE=$(json_get "$OUT/02-emissao.json" chaveAcesso)
  echo "HTTP $code status=$status chave=$CHAVE idDps=$(json_get "$OUT/02-emissao.json" idDps)"
  python3 -m json.tool "$OUT/02-emissao.json" | grep -A 10 '"erros"' || true
  if [ "$code" = "502" ]; then echo "Falha de comunicacao: estado incerto, NAO reemitir as cegas."; exit 2; fi
  if [ "$status" != "AUTORIZADA" ] || [ -z "$CHAVE" ]; then
    echo "Sem autorizacao. Veja $OUT/02-emissao.json (sem senha/certificado)."; exit 0
  fi
fi

echo "== 3/5 Consulta da NFS-e =="
code=$(curl -s -o "$OUT/03-consulta.json" -w '%{http_code}' "$BASE/api/v1/nfse/$CHAVE")
echo "HTTP $code status=$(json_get "$OUT/03-consulta.json" status)"

if [ "$CANCELAR" = "1" ]; then
  confirmar "Cancelar esta NFS-e em PRODUCAO RESTRITA com $PAYLOAD_CANCELAMENTO?" \
    || { echo "Nao cancelou. Evidencias em $OUT"; exit 0; }
  echo "== 4/5 Cancelamento (evento 101101 assinado) =="
  code=$(curl -s -o "$OUT/04-cancelamento.json" -w '%{http_code}' -X POST \
    "$BASE/api/v1/nfse/$CHAVE/cancelamentos" \
    -H 'Content-Type: application/json' -d @"$PAYLOAD_CANCELAMENTO")
  echo "HTTP $code status=$(json_get "$OUT/04-cancelamento.json" status)"
  python3 -m json.tool "$OUT/04-cancelamento.json" | grep -A 10 '"erros"' || true
  if [ "$code" = "502" ]; then echo "Falha de comunicacao: consultar o evento antes de repetir."; fi

  echo "== 5/5 Consulta do evento de cancelamento 101101/1 =="
  code=$(curl -s -o "$OUT/05-evento-cancelamento.json" -w '%{http_code}' \
    "$BASE/api/v1/nfse/$CHAVE/eventos/101101/1")
  echo "HTTP $code status=$(json_get "$OUT/05-evento-cancelamento.json" status)"
fi

echo
echo "Pronto. Evidencias em: $OUT"

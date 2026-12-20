# Kit de teste NFS-e em Producao Restrita: XML -> emissao -> consulta ->
# cancelamento -> consulta do evento. Sem certificado/senha aqui: a app
# local assina e transmite (mTLS) com o A1 configurado no servidor.
# Uso: .\testar-nfse.ps1                 pede confirmacao antes de emitir/cancelar
#      .\testar-nfse.ps1 -Sim            sem confirmacao
#      .\testar-nfse.ps1 -SemCancelar
#      .\testar-nfse.ps1 -ChaveAcesso <50 posicoes>   pula emissao
param(
  [string]$BaseUrl = "http://localhost:8080",
  [string]$PayloadEmissao = "$PSScriptRoot\payload-emissao.json",
  [string]$PayloadCancelamento = "$PSScriptRoot\payload-cancelamento.json",
  [string]$ChaveAcesso = "",
  [switch]$Sim,
  [switch]$SemCancelar
)
$ErrorActionPreference = "Stop"
$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$out = Join-Path $PSScriptRoot "resultado-$stamp"
New-Item -ItemType Directory -Force $out | Out-Null

function Save-Json($name, $obj) {
  $obj | ConvertTo-Json -Depth 20 | Set-Content -Encoding UTF8 (Join-Path $out $name)
}
function Call-Api($method, $path, $bodyFile, $headers) {
  $body = if ($bodyFile) { Get-Content -Raw $bodyFile } else { $null }
  try {
    $r = Invoke-WebRequest -Method $method -Uri "$BaseUrl$path" -Headers $headers `
      -ContentType "application/json" -Body $body -UseBasicParsing
    return @{ Http = [int]$r.StatusCode; Json = ($r.Content | ConvertFrom-Json) }
  } catch {
    $resp = $_.Exception.Response
    if ($null -eq $resp) { throw "App nao respondeu em $BaseUrl - ela esta rodando? ($($_.Exception.Message))" }
    $reader = New-Object System.IO.StreamReader($resp.GetResponseStream())
    $text = $reader.ReadToEnd()
    try { $json = $text | ConvertFrom-Json } catch { $json = @{ raw = $text } }
    return @{ Http = [int]$resp.StatusCode; Json = $json }
  }
}
function Confirmar($pergunta) {
  if ($Sim) { return $true }
  $ok = Read-Host "$pergunta [s/N]"
  return $ok -in @("s", "S", "sim", "Sim")
}

$chave = $ChaveAcesso
if (-not $chave) {
  Write-Host "== 1/5 XML_ONLY (nao transmite) =="
  $xml = Call-Api "POST" "/api/v1/nfse/xml" $PayloadEmissao @{}
  Save-Json "01-xml.json" $xml.Json
  Write-Host "HTTP $($xml.Http) status=$($xml.Json.status) layout=$($xml.Json.layoutVersion) ambiente=$($xml.Json.ambiente)"
  if ($xml.Json.status -ne "XML_GERADO") { Write-Host "Parou: XML nao gerou. Veja 01-xml.json"; exit 1 }

  if (-not (Confirmar "Emitir agora na Sefin em PRODUCAO RESTRITA (homologacao)?")) {
    Write-Host "Nao emitiu. XML salvo em $out"; exit 0
  }

  Write-Host "== 2/5 Emissao (assina + transmite) =="
  $em = Call-Api "POST" "/api/v1/nfse/emissoes" $PayloadEmissao @{ "Idempotency-Key" = "teste-pr-$stamp" }
  Save-Json "02-emissao.json" $em.Json
  Write-Host "HTTP $($em.Http) status=$($em.Json.status) chave=$($em.Json.chaveAcesso) idDps=$($em.Json.idDps)"
  if ($em.Json.erros) { $em.Json.erros | ConvertTo-Json -Depth 10 | Write-Host }
  if ($em.Http -eq 502) { Write-Host "Falha de comunicacao: estado incerto, NAO reemitir as cegas."; exit 2 }
  if ($em.Json.status -ne "AUTORIZADA" -or -not $em.Json.chaveAcesso) {
    Write-Host "Sem autorizacao. Veja 02-emissao.json (sem senha/certificado)."; exit 0
  }
  $chave = $em.Json.chaveAcesso
}

Write-Host "== 3/5 Consulta da NFS-e =="
$consulta = Call-Api "GET" "/api/v1/nfse/$chave" $null @{}
Save-Json "03-consulta.json" $consulta.Json
Write-Host "HTTP $($consulta.Http) status=$($consulta.Json.status)"

if (-not $SemCancelar) {
  if (-not (Confirmar "Cancelar esta NFS-e em PRODUCAO RESTRITA com $PayloadCancelamento?")) {
    Write-Host "Nao cancelou. Evidencias em $out"; exit 0
  }
  Write-Host "== 4/5 Cancelamento (evento 101101 assinado) =="
  $canc = Call-Api "POST" "/api/v1/nfse/$chave/cancelamentos" $PayloadCancelamento @{}
  Save-Json "04-cancelamento.json" $canc.Json
  Write-Host "HTTP $($canc.Http) status=$($canc.Json.status)"
  if ($canc.Json.erros) { $canc.Json.erros | ConvertTo-Json -Depth 10 | Write-Host }
  if ($canc.Http -eq 502) { Write-Host "Falha de comunicacao: consultar o evento antes de repetir." }

  Write-Host "== 5/5 Consulta do evento de cancelamento 101101/1 =="
  $evento = Call-Api "GET" "/api/v1/nfse/$chave/eventos/101101/1" $null @{}
  Save-Json "05-evento-cancelamento.json" $evento.Json
  Write-Host "HTTP $($evento.Http) status=$($evento.Json.status)"
}

Write-Host ""
Write-Host "Pronto. Evidencias em: $out"

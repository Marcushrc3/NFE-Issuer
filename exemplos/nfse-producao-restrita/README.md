# Teste NFS-e em Produção Restrita — emissão, consulta e cancelamento

Kit pronto para testar o MVP inteiro sem montar payload/curl na mão:
XML_ONLY → emissão → consulta → cancelamento → consulta do evento.
Nenhum certificado ou senha fica aqui; a app local assina/transmite
(mTLS) com o A1 configurado no servidor.

## 1. Ajuste os valores de exemplo

`payload-emissao.json` é fictício (Rio de Janeiro). Antes de emitir,
ajuste para o prestador do seu certificado:

- `servico.codigoMunicipioPrestacao`: IBGE do município do prestador;
- `servico.codigoTributacaoMunicipal`: código desse município
  (`"101"` é o exemplo do Rio, 3 dígitos — não usar `"010101"`);
- `servico.dataPrestacao`: data recente;
- `tomador`: documento/nome de teste.

`payload-cancelamento.json` já vem pronto: `codigoMotivo` `1` (erro na
emissão), `2` (serviço não prestado) ou `9` (outros) e `motivo` com
15 a 255 caracteres. Troque se quiser outro motivo.

## 2. Suba a app (segredo só no seu ambiente)

```bash
export NFSE_AMBIENTE=PRODUCAO_RESTRITA
export NFSE_PRESTADOR_CNPJ=<cnpj-do-prestador-do-certificado>
export NFSE_PRESTADOR_NOME="<nome do prestador>"
export NFSE_PRESTADOR_CODIGO_MUNICIPIO=<ibge-7-digitos>
export NFSE_CERTIFICADO_PATH=/caminho/seguro/certificado.p12
read -s NFSE_CERTIFICADO_SENHA && export NFSE_CERTIFICADO_SENHA
export NFSE_TRANSMISSAO_ENABLED=true
# opcional, se a Sefin rejeitar o algoritmo padrão de assinatura:
# export NFSE_ASSINATURA_ALGORITMO=SHA256
mvn spring-boot:run
```

PowerShell: mesmo conjunto com `$env:NFSE_... = "..."`, sem salvar a
senha em arquivo versionado.

## 3. Rode o kit

```powershell
.\testar-nfse.ps1
```
```bash
chmod +x testar-nfse.sh && ./testar-nfse.sh
```

O script pede confirmação antes de emitir e de novo antes de cancelar,
gera `Idempotency-Key` única e salva tudo em `resultado-<data-hora>/`
(`01-xml.json` … `05-evento-cancelamento.json`).

Variações: `--sim` / `-Sim` pula as confirmações; `--sem-cancelar` /
`-SemCancelar` para na consulta; `CHAVE_ACESSO=<50 posições>` /
`-ChaveAcesso <...>` pula a emissão e testa consulta + cancelamento de
uma nota já emitida em homologação.

## 4. Como ler o resultado

- Emissão: `201 AUTORIZADA` com `chaveAcesso`; `422 REJEITADA` com
  `erros` oficiais; `502` é estado incerto — não reemitir às cegas.
- Cancelamento: `201 REGISTRADO` com o XML do evento; `422 REJEITADA`
  (ex.: já cancelada, fora do prazo municipal) com `erros` oficiais;
  `502` é incerto — consulte o evento `101101/1` antes de repetir.
- Sem `NFSE_TRANSMISSAO_ENABLED=true`, emissão/consulta/cancelamento
  devolvem `503` explícito. Produção não é habilitada nesta etapa.

# NF-e Service

## Overview

REST service that issues Brazilian electronic invoices (NF-e, layout 4.00 / PL_010f).

The application receives a strongly-typed JSON request, builds the NF-e domain aggregate, generates the XML (JAXB) in the exact official schema order, validates it against the **official PL_010f XSDs bundled in the classpath**, and either returns the unsigned XML or signs it (XMLDSig with an A1 PKCS#12 certificate) and transmits it to the configured SEFAZ endpoint.

The service is fully independent from any legacy system: the only entry point is the HTTP API, and future integrations can plug in through adapters around the same application/domain layers.

## Current Status

**Implemented**

- `POST /api/v1/nfe` — NF-e emission endpoint (details in [API](#api) and Swagger UI).
- `processingMode = XML_ONLY`: generates and XSD-validates the unsigned `infNFe`; returns the XML. No credentials or SEFAZ contact.
- `processingMode = EMIT`: signs the exact generated XML, validates the signed document against the complete official schema, transmits it to SEFAZ and maps the outcome to `AUTHORIZED` / `REJECTED` / `PROCESSING`. Never fabricates an authorization result.
- Access key (44-digit `chave de acesso`) with official modulo-11 check digit (`cDV`); explicit `cDV` mismatch is rejected.
- Official `cNF` validation: XSD pattern (`[0-9]{8}`) plus NT 2019.001 rule **B03-10** (rejection 897): the 20 prohibited repeated/sequential values and `cNF ≠ nNF`. The API never generates or defaults `cNF`.
- Full API surface for a schema-valid NF-e request: `ide` identification fields, issuer identity + `IE` (Inscrição Estadual, official `TIe` pattern) and address, recipient identity + `IE`/`indIEDest` (official `TIeDest` pattern), product tributary fields (`cEAN`, `cEANTrib`, `uTrib/qTrib/vUnTrib`, `indTot`), item taxation (ICMS 00/30/40, IPI, PIS, COFINS, II, IS, IBSCBS/RTC incl. `gCBS`/`gTribRegular`), `taxTotals`/`ICMSTot`, explicit commercial totals (`vFrete`, `vSeg`, `vDesc`, `vOutro`, `vNF` — pass-through, no derivation), payment and transport (`modFrete` + carrier).
- XMLDSig signing (RSA-SHA1 / SHA-1, official NF-e parameters) and hardened XML parsing (XXE protection, DOCTYPE rejected).
- SEFAZ NFeAutorizacao4 transmission adapter (opt-in) with structured result mapping; integration tests use an in-process SEFAZ mock.
- Multi-document layout architecture: `DocumentType`, `DocumentProvider` and immutable `LayoutProfile` catalog with deterministic selection (explicit, `AUTO` or default) — NF-e 4.00 / PL_010f (`NFE_4_00_PL_010F`) is the only implemented profile.
- `GET /api/v1/document-layouts` — read-only catalog of supported documents, providers and profiles.
- Standardized `ErrorResponse` body for all 4xx/5xx failures.

**Partially implemented / not yet exposed by the API**

- `ItemDto`: `cest`, `xPed`, `nItemPed` and per-item import details exist in the domain but are not exposed yet.
- `TaxTotals.is` maps to `total/ISTot`. `TaxTotals.ibsCbs` maps only `IBSCBSTot/vBCIBSCBS`: the `gIBS`/`gCBS` total groups require presumed-credit totals (`vCredPres`/`vCredPresCondSus`) that are not modeled, so jurisdiction/amount/CBS totals are rejected explicitly when informed — never silently dropped.
- PIS/COFINS/IPI official variant groups (`PISAliq`, `PISQtde`, `PISST`, `IPITrib`, `IPINT`, …) are deliberately unsupported by the current mapper.
- `ICMSTot` monophase fields and several optional `transp` groups (`retTransp`, vehicles, volumes) are not modeled.
- `infNFeSupl` (QRCode) is not generated (optional in the schema).
- Business/fiscal rules are not implemented: e.g. IE obligation per tax regime, CST cross-field checks beyond the schema.

**Not implemented**

- Persistence/storage of emissions or protocols.
- DANFE generation.
- Contingency emission modes (FS/FSDA/SVC, …).
- Batch or asynchronous processing; retries.

## Architecture

```
Client (REST JSON)
   ↓
API layer          controllers + DTOs + Bean Validation + ErrorResponse
   ↓
Application layer  NfeEmissionService (XML_ONLY/EMIT orchestration),
                   access-key generation, SEFAZ transmission orchestration
   ↓
Domain layer       NfeEmission aggregate and value objects (no XML/JAXB concepts,
                   no fiscal calculations — every value is explicit)
                   + layout catalog: DocumentType / DocumentProvider /
                   LayoutProfile (pure domain, no Spring/JAXB/Jackson/HTTP)
   ↓
XML/XSD layer      NfeXmlMapper + JAXB model (exact PL_010f element order)
                   + NfeXmlValidator (bundled official XSDs, classpath-only),
                   bound to the NF-e profile via document-level boundaries
                   (DocumentXmlGenerator / DocumentXmlValidator)
   ↓
Signature layer    XmlDsigSigner (XMLDSig, A1 PKCS#12 credentials)
   ↓
SEFAZ adapter      SefazTransmitter → NFeAutorizacao4 WebService
```

Future integrations enter through the same application/domain contracts via adapters — the domain does not know about HTTP, XML or SEFAZ.

## Documentos, provedores e perfis de layout

A aplicação separa três conceitos — nunca os trate como sinônimos:

- **Documento** (`DocumentType`): o tipo de documento fiscal. Hoje apenas `NFE`; `NFSE` é uma enumeração preparada para o futuro, **sem implementação**.
- **Provedor** (`DocumentProvider`): quem opera o modelo do documento. `SEFAZ` (NF-e) é o único implementado; `NATIONAL` (Sistema Nacional da NFS-e) é o slot declarado para a futura NFS-e; `MUNICIPAL` apenas prepara a enumeração.
- **Perfil de layout** (`LayoutProfile`): identidade estável e imutável que amarra documento, provedor, **versão de layout** (ex.: `4.00`), **pacote de schemas** (ex.: `PL_010f`), status (`ACTIVE`/`DEPRECATED`/`DISABLED`) e se é o perfil padrão. Versão de layout, versão de XSD, nota técnica e ambiente são conceitos distintos.

O catálogo (`LayoutProfileCatalog.standard()`) é configurado em código e valida seus invariantes na construção: ids únicos, no máximo um padrão por combinação documento+provedor, padrão sempre `ACTIVE`. O resolvedor (`LayoutProfileResolver`) é determinístico:

1. Seletor explícito → resolve exatamente aquele perfil (inexistente, `DISABLED` ou incompatível com documento/provedor → HTTP 400).
2. Omitido, vazio ou `AUTO` → perfil padrão ativo do documento/provedor.
3. `DEPRECATED` só é selecionável explicitamente e enquanto a política do catálogo permitir.
4. Sem perfil compatível → erro de validação claro.

Para consultar os perfis disponíveis: `GET /api/v1/document-layouts` (ver [API](#api)).

Para adicionar um novo perfil no futuro: registrar a combinação documento/provedor no catálogo, criar o `LayoutProfile` correspondente e fornecer o par gerador/validador do documento (`DocumentXmlGenerator` / `DocumentXmlValidator`) — nenhuma mudança nos tipos de domínio é necessária, e perfis sem implementação funcional nunca são anunciados.

> NF-e é o único documento implementado neste incremento. NFS-e não está disponível.

## Tech Stack

- Java 21
- Spring Boot 3.5.0 (Web, Validation)
- Maven 3.9+ (no Maven wrapper in the repository)
- JAXB (`jakarta.xml.bind-api` + Glassfish `jaxb-runtime`)
- JDK XMLDSig (RSA-SHA1 / SHA-1, official NF-e signing parameters)
- springdoc-openapi 2.8.6 (Swagger UI / OpenAPI)
- JUnit 5 + Mockito + Spring Test (tests)

## Requirements

- JDK 21
- Maven 3.9+ on `PATH` (the project has no `mvnw` wrapper)
- Internet access for the first Maven dependency download
- For `EMIT`: an A1 certificate in PKCS#12 format and SEFAZ network access (see [Configuration](#configuration))

## Running locally

```bash
mvn spring-boot:run
```

The application starts on `http://localhost:8080` (default Spring Boot port — no `server.port` override).

- Swagger UI: http://localhost:8080/swagger-ui/index.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs

### Configuration

`src/main/resources/application.yml`:

| Property | Default | Purpose |
|---|---|---|
| `nfe.signing.enabled` | `false` (`NFE_SIGNING_ENABLED`) | Enables XMLDSig signing for `EMIT` |
| `nfe.signing.keystore-path` | empty (`NFE_SIGNING_KEYSTORE_PATH`) | PKCS#12 A1 certificate path |
| `nfe.signing.keystore-password` | empty (`NFE_SIGNING_KEYSTORE_PASSWORD`) | Keystore password |
| `nfe.signing.alias` | empty (`NFE_SIGNING_ALIAS`) | Key alias |
| `nfe.sefaz.enabled` | `false` | Enables real SEFAZ transmission for `EMIT` |
| `nfe.sefaz.endpoint` | SEFAZ-SP homologation | NFeAutorizacao4 WebService URL |
| `nfe.sefaz.uf` / `nfe.sefaz.environment` | `SP` / `HOMOLOGATION` | Target SEFAZ environment |

Secrets are supplied through environment variables at runtime and are never committed to source control.

For local `EMIT` testing there is a committed TEST-ONLY self-signed keystore (`src/test/resources/testcert/nfe-test.p12`, alias `nfe-test`, password `changeit`). Use it only against a local SEFAZ mock — real SEFAZ environments accept only ICP-Brasil (A1) certificates.

> The project has **not** performed a real SEFAZ authorization: the integration tests use an in-process SEFAZ mock (SOAP 1.2 `NFeAutorizacao4` responses). This is not a production-readiness statement.

### TLS com a SEFAZ (cadeia ICP-Brasil)

O endpoint de homologação SEFAZ-SP usa certificado TLS emitido pela cadeia
**ICP-Brasil** (raiz `Autoridade Certificadora Raiz Brasileira v10`), que **não**
está no truststore padrão do JDK — sem configuração, o transmissor falha o
handshake TLS com `PKIX path building failed`. A validação de certificados nunca
deve ser desativada.

A raiz oficial está empacotada em `src/main/resources/trust/icp-brasil-v10.pem`
(fonte: ITI — Repositório AC-Raiz,
`https://www.gov.br/iti/pt-br/assuntos/repositorio/repositorio-ac-raiz`).
Crie um truststore dedicado **fora do repositório**:

```powershell
keytool -importcert -noprompt -alias icp-brasil-v10 `
  -file src\main\resources\trust\icp-brasil-v10.pem `
  -keystore C:\caminho\seguro\sefaz-truststore.p12 -storetype PKCS12 `
  -storepass <SENHA-ESCOLHIDA-PELO-OPERADOR>
```

Inicie a aplicação apontando para ele (a senha vem de variável/cofre do ambiente,
nunca de código nem de arquivo versionado):

```powershell
mvn spring-boot:run "-Dspring-boot.run.jvmArguments=-Djavax.net.ssl.trustStore=C:\caminho\seguro\sefaz-truststore.p12 -Djavax.net.ssl.trustStorePassword=%NFE_TRUSTSTORE_PASSWORD%"
```

Teste de conectividade manual (não envia NF-e; faz GET — o **403** esperado prova
que o handshake TLS funcionou):

```powershell
mvn test -Dnfe.sefaz.connectivity=true -Dtest=NfeSefazHomologationConnectivityTest `
  "-Djavax.net.ssl.trustStore=C:\caminho\seguro\sefaz-truststore.p12" `
  "-Djavax.net.ssl.trustStorePassword=%NFE_TRUSTSTORE_PASSWORD%"
```

> O servidor de homologação rejeita HTTP/2 (`RST_STREAM: Use HTTP/1.1`). O teste
> de conectividade usa HTTP/1.1 explicitamente; o transmissor atual usa o default
> do `HttpClient` — antes da primeira transmissão real é necessário fixar HTTP/1.1
> no transmissor (pendência registrada para o incremento da primeira transmissão).

## API

### `GET /api/v1/document-layouts` — supported layout catalog

Read-only catalog of documents, providers and implemented profiles. Only profiles with a functional implementation are listed; declared slots without profiles (NFS-e/National) appear with an empty list:

```json
{
  "documents": [
    {
      "documentType": "NFE",
      "provider": "SEFAZ",
      "profiles": [ { "id": "NFE_4_00_PL_010F", "version": "4.00", "status": "ACTIVE", "default": true } ]
    },
    { "documentType": "NFSE", "provider": "NATIONAL", "profiles": [] }
  ]
}
```

### `POST /api/v1/nfe` — issue an NF-e

Request and response examples, field documentation, enum values and status codes are available in Swagger UI (`http://localhost:8080/swagger-ui/index.html`).

The optional `layoutProfileId` field selects the layout profile: omit it, send `null`/blank or `"AUTO"` to use the default active profile (`NFE_4_00_PL_010F`) deterministically; send an explicit id to require exactly that profile. Unknown, disabled or non-NF-e profiles fail with HTTP 400. Requests without the field keep working unchanged.

| `processingMode` | Behaviour |
|---|---|
| `XML_ONLY` | Generate → validate unsigned `infNFe` against official XSD → return `202` with `status = XML_GENERATED` and the unsigned XML. |
| `EMIT` | Generate → sign → validate the signed document → transmit to SEFAZ → return `202` with `status = AUTHORIZED`, `REJECTED` or `PROCESSING`. Requires signing + SEFAZ configuration. |

Response statuses (always with a JSON body):

| HTTP | Meaning |
|---|---|
| `202` | Processed — see `status` field (`XML_GENERATED`, `AUTHORIZED`, `REJECTED`, `PROCESSING`) |
| `400` | Invalid request: bean validation, domain invariants (including the official `cNF` rules), access-key `cDV` mismatch, unsupported ICMS taxation, or generated-XML XSD validation failure |
| `500` | Signing/SEFAZ configuration error, SEFAZ transmission failure, or unexpected internal error |

Enums currently accepted: `operationType` (`IMPORT`, `TRANSFER`, `EXPORT`), `processingMode` (`XML_ONLY`, `EMIT`), `ieStatus` (`CONTRIBUTOR`, `EXEMPT`, `NOT_CONTRIBUTOR`), `indicator` (`IMMEDIATE`, `DEFERRED`). Freight mode and tax codes are plain strings validated by the official XSD enumeration/patterns.

### EMIT prerequisites

`EMIT` does **not** fabricate anything: signing credentials and a SEFAZ transmitter must be configured, otherwise the request fails with a controlled configuration error (`500`).

### `POST /api/v1/nfse/xml` — gerar o XML da DPS da NFS-e (XML_ONLY)

Etapa inicial da NFS-e nacional (NFSE-04): recebe o JSON canônico do contrato
registrado em `docs/fiscal/nfse-escopo.md` §6.9, gera o XML da DPS no leiaute
configurado (`nfse.layout.version=1.02`), valida contra o XSD oficial e devolve
o XML. **Não assina, não transmite e não persiste.** Prestador, versão do
leiaute e ambiente vêm da configuração do servidor (`nfse.*` em
`application.yml`, com defaults fictícios para teste local) — nunca do payload.

Teste local (dados fictícios):

```bash
mvn spring-boot:run
curl -s -X POST http://localhost:8080/api/v1/nfse/xml \
  -H 'Content-Type: application/json' \
  -d '{
    "referenciaExterna": "pedido-123",
    "tomador": {"tipoDocumento": "CNPJ", "documento": "00000000000200",
                "nome": "Empresa Exemplo LTDA", "email": "financeiro@exemplo.com.br"},
    "servico": {"codigoTributacaoNacional": "010101", "codigoTributacaoMunicipal": "101",
                "descricao": "Desenvolvimento de software",
                "codigoMunicipioPrestacao": "3304557", "dataPrestacao": "2026-12-17"},
    "valores": {"valorServico": 1500.00, "descontoIncondicionado": 0.00, "valorDeducoes": 0.00},
    "tributacao": {"iss": {"retido": false, "aliquota": 5.00},
                   "ibsCbs": {"cst": "000", "cClassTrib": "000001",
                              "codigoIndicadorOperacao": "010101",
                              "usoConsumoPessoal": false,
                              "detalhe": {"codigoCreditoPresumido": "01"}}}
  }'
```

A resposta traz `status=XML_GERADO`, `layoutVersion`, `ambiente`, série/número
gerados pelo servidor e o `xml`. Campo desconhecido é rejeitado (400); o header
`X-Nfse-Layout-Version` só funciona com
`nfse.layout.allow-request-override=true`.

Opcionais do payload (NFSE-06): `destinatario` (mesmo formato do `tomador`;
ausente significa destinatário igual ao tomador), `tributacao.pisCofins`
(`cst`, `valorPis`, `valorCofins` — grupo presente só quando informado, P7) e
o detalhe de IBS/CBS acima (`detalhe.tributacaoRegular` e
`detalhe.diferimento` também são aceitos). Nos CST 400, 410 e 820 o detalhe e
o `codigoIndicadorOperacao` são rejeitados (`ind_gIBSCBS=0`, NT 009 item
2.16). Códigos do exemplo são fictícios, só para teste local do XML.

Assinatura (NFSE-07): o endpoint acima continua `XML_ONLY` e não assina.
A assinatura XMLDSig da DPS existe no serviço
(`NfseXmlService.gerarXmlAssinado`) para a etapa de emissão: A1 (PKCS#12)
só via ambiente/cofre (`NFSE_CERTIFICADO_PATH`/`NFSE_CERTIFICADO_SENHA`),
algoritmo padrão do manual RSA-SHA1 (`NFSE_ASSINATURA_ALGORITMO=SHA256` é
opção explícita a confirmar em Produção Restrita). Sem certificado
configurado, assinar devolve erro controlado.

Emissão em Produção Restrita (NFSE-08): `POST /api/v1/nfse/emissoes` com o
**mesmo payload** acima e header `Idempotency-Key` gera, assina e transmite
para a Sefin Nacional (`POST {nfse.transmissao.base-url}/nfse`, JSON
`dpsXmlGZipB64`, mTLS com o mesmo A1). É opt-in e desligada por padrão.
Para testar com seu certificado, sem colocar segredo no repo/chat:

```bash
export NFSE_AMBIENTE=PRODUCAO_RESTRITA
export NFSE_PRESTADOR_CNPJ=<cnpj-do-prestador-do-certificado>
export NFSE_PRESTADOR_NOME="<nome do prestador>"
export NFSE_PRESTADOR_CODIGO_MUNICIPIO=<ibge-7-digitos>
export NFSE_CERTIFICADO_PATH=/caminho/seguro/certificado.p12
read -s NFSE_CERTIFICADO_SENHA && export NFSE_CERTIFICADO_SENHA
export NFSE_TRANSMISSAO_ENABLED=true
# opcional, se a Sefin rejeitar o algoritmo padrão:
# export NFSE_ASSINATURA_ALGORITMO=SHA256
mvn spring-boot:run
curl -s -X POST http://localhost:8080/api/v1/nfse/emissoes \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: teste-producao-restrita-1' \
  -d @payload.json
```

Resposta: `201` + `status=AUTORIZADA` com `chaveAcesso`/`idDps`/`nfseXml`
quando a Sefin autoriza; `422` + `REJEITADA` com `erros` oficiais
preservados; `202` em processamento; `502` em falha de comunicação (estado
incerto, não reemitir às cegas). Sem `NFSE_TRANSMISSAO_ENABLED=true`, o
endpoint devolve `503` explícito. Produção não é habilitada nesta etapa.
Idempotência é mínima em memória; persistência é a NFSE-11.

Consulta em Produção Restrita (NFSE-09): com a mesma configuração acima,
`GET /api/v1/nfse/{chaveAcesso}` consulta a NFS-e e
`GET /api/v1/nfse/{chaveAcesso}/eventos/{tipoEvento}/{numSeqEvento}`
consulta um evento específico (ex.: cancelamento `101101`, sequencial `1`),
via `GET {nfse.transmissao.base-url}/nfse/{chaveAcesso}` e
`.../eventos/{tipoEvento}/{numSeqEvento}` na Sefin, mTLS com o mesmo A1.
Resposta: `200` + `status=ENCONTRADA` com `nfseXml` ou `eventos[].eventoXml`
decodificados; `404` + `NAO_ENCONTRADA` quando a Sefin não localiza;
`403` + `SEM_PERMISSAO`; `502` + `FALHA_COMUNICACAO`. Sem transmissão
habilitada, `503` explícito. Ambiente/versão/certificado são do servidor;
parâmetro de consulta é rejeitado. A coleção de eventos sem
tipo/sequencial não é exposta (Produção Restrita observada responde 405;
ver `docs/fiscal/nfse-fontes.md` §5).

```bash
curl -s http://localhost:8080/api/v1/nfse/<chaveAcesso-50-posicoes>
curl -s http://localhost:8080/api/v1/nfse/<chaveAcesso-50-posicoes>/eventos/101101/1
```

Cancelamento em Produção Restrita (NFSE-10): com a mesma configuração,
`POST /api/v1/nfse/{chaveAcesso}/cancelamentos` registra o evento
`101101` assinado com o A1 do servidor, via
`POST {nfse.transmissao.base-url}/nfse/{chaveAcesso}/eventos` (JSON
`pedidoRegistroEventoXmlGZipB64`, mTLS). Corpo só com código e motivo;
autor/ambiente/versão/certificado são do servidor e campo desconhecido
é rejeitado:

```bash
curl -s -X POST http://localhost:8080/api/v1/nfse/<chaveAcesso-50-posicoes>/cancelamentos \
  -H 'Content-Type: application/json' \
  -d '{"codigoMotivo":"1","motivo":"Erro na emissao em teste de homologacao"}'
```

`codigoMotivo`: `1` erro na emissão, `2` serviço não prestado, `9`
outros; `motivo` de 15 a 255 caracteres. Resposta: `201` +
`status=REGISTRADO` com `eventoXml`; `422` + `REJEITADA` com `erros`
oficiais; `502` + `FALHA_COMUNICACAO` (incerto: consultar o evento
antes de repetir); sem transmissão habilitada, `503`. Prazo de
cancelamento não é presumido: fora do prazo, a Sefin rejeita.

Kit de teste pronto (JSONs de emissão/cancelamento + scripts
bash/PowerShell que pedem confirmação antes de emitir/cancelar e
salvam as evidências): `exemplos/nfse-producao-restrita/`.

## Testing

```bash
mvn test
```

Notable test suites:

- `NfeEmissionServiceTest` — orchestration and API→domain mapping.
- `NfeEmissionServiceRealPipelineTest` — real generator + validator + signer wired into the service (SEFAZ mocked).
- `NfeXmlGeneratorTest` / `NfeXmlValidatorTest` — XML generation order and official XSD validation.
- `NfeAccessKeyGeneratorTest` — official modulo-11 check digit.
- `NfeEmissionFlowIntegrationTest` — full HTTP end-to-end flow against an in-process SEFAZ mock (no real SEFAZ contact, no production certificates).
- `LayoutProfileCatalogTest` / `LayoutProfileResolverTest` — catalog invariants and deterministic profile selection rules.
- `DocumentLayoutsControllerTest` — document layout catalog endpoint.

> Current known state: the full suite runs with `mvn test` — **534 tests, 0 failures, 0 errors, 2 skipped** (`NfeSefazTransmitterIntegrationTest` and `NfeSefazHomologationConnectivityTest`, which require a real SEFAZ environment and are `@Disabled` by design). All HTTP end-to-end scenarios in `NfeEmissionFlowIntegrationTest` (XML_ONLY and EMIT against an in-process SEFAZ mock) pass.

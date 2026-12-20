# NFS-e nacional — Fontes oficiais e versionamento de leiaute/XSD

> Base documental fiscal da NFS-e nacional — tarefa **NFSE-01** de
> [`docs/backlog-nfse.md`](../../backlog-nfse.md).
>
> Regra inegociável deste repositório: **nenhuma afirmação fiscal sem fonte
> oficial.** O que não puder ser confirmado em fonte oficial fica registrado
> como **"a verificar"**, nunca como especificação.
>
> **Data da consulta:** 2026-12-10.

---

## 1. Órgãos oficiais

| Órgão | Papel |
|---|---|
| **Comitê Gestor da NFS-e (CGNFS-e)** | Gestão do padrão nacional da NFS-e; edita as Notas Técnicas (SE/CGNFS-e) que definem o leiaute. |
| **Receita Federal do Brasil (RFB)** | Administra a plataforma NFS-e nacional; publica Atos Conjuntos com o CGIBS. |
| **Comitê Gestor do IBS e da CBS (CGIBS)** | Normatiza o IBS e a CBS (Reforma Tributária do Consumo), que alteram o leiaute da NFS-e. |

---

## 2. Inventário de fontes oficiais

Todas as URLs abaixo foram acessadas em **2026-12-10**.

| # | Órgão | Título / conteúdo | URL oficial | Versão / vigência observada |
|---|---|---|---|---|
| 1 | CGNFS-e / RFB | Portal Nacional da NFS-e (página principal) | https://www.gov.br/nfse/pt-br | — |
| 2 | CGNFS-e / RFB | Documentação técnica (índice) | https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica | — |
| 3 | CGNFS-e / RFB | **Documentação Atual (Produção)** — guias, manuais, anexos, XSDs e endpoints vigentes | https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/documentacao-atual | Leiautes 1.01 e 1.02 em operação paralela |
| 4 | CGNFS-e / RFB | Documentação Técnica (Homologação/testes — Produção Restrita) | https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/producao-restrita | — |
| 5 | CGNFS-e / RFB | APIs — Prod. Restrita e Produção | https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/apis-prod-restrita-e-producao | — |
| 6 | CGNFS-e / RFB | **RTC** — Reforma Tributária do Consumo (grupos IBS/CBS e Notas Técnicas) | https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/rtc | NT 001…010 |
| 7 | CGNFS-e / RFB | Atualizações e Implantações (histórico de releases) | https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/atualizacoes-e-implantacoes | — |
| 8 | CGNFS-e / RFB | Cronograma das Releases da Nota Técnica 009 | https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/atualizacoes-e-implantacoes/cronograma-das-releases-da-nota-tecnica-009 | Releases 1–4 da NT 009 |
| 9 | RFB / CGIBS | Ato Conjunto RFB/CGIBS nº 7/2026 (11/11/2026, DOU 13/11/2026) — cronograma de obrigatoriedade de IBS/CBS | https://www.gov.br/nfse/pt-br/noticias/cgnfs-e-informa-ato-conjunto-rfb-cgibs-no-7-2026-atualiza-o-cronograma-de-obrigatoriedade-de-emissao-da-nfs-e-para-ibs-e-cbs | PDF: https://cgibs.gov.br/upload/arquivos/202611/13061456-ato-conjunto-7-rfb-cgibs-alteracao-ato-4.pdf |

> A página "Documentação técnica" também lista o link **"Leiaute e esquemas
> antigos (julho de 2022 a 28/09/2025)"** (leiautes históricos). Ele é
> referência para comparação histórica e não foi usado como base da versão
> adotada.

---

## 3. Versão de leiaute/XSD adotada

- **Adotada:** leiaute **1.02**, definido pela **Nota Técnica SE/CGNFS-e
  nº 009** (NT 009). Publicação da NT 009 versão **1.02** em **23/10/2026**.
- **Relação leiaute × NTs (fonte: "Documentação Atual"):**
  - Leiaute **1.01** = **NT 004 + NT 007**.
  - Leiaute **1.02** = **NT 009**.
- **Vigência da NT 009 em produção** (fonte: cronograma oficial das releases):

  | Release | Produção Restrita (homologação) | Produção |
  |---|---|---|
  | 1 | 20/10/2026 — implantado | 08/12/2026 — implantado |
  | 2 | 24/11/2026 — implantado | 08/12/2026 — implantado |
  | 3 | 07/12/2026 — implantado | 08/12/2026 — implantado |
  | 4 | previsto 24/12/2026 | previsto 24/12/2026 |

- Na data da consulta, **os dois leiautes (1.01 e 1.02) operam em paralelo em
  Produção** (fonte: "Documentação Atual"): dois endpoints de emissão Sefin
  Nacional e de compartilhamento ADN, versões 1.01 (NT004+NT007) e 1.02
  (NT009). A parte web (Emissor Nacional, Painel Municipal e Consulta Pública)
  já reflete a NT 009.

### O que muda do leiaute 1.01 para o 1.02 (NT 009)

Itens extraídos do cronograma oficial das releases da NT 009:

- **Item 2.16 (Release 1):** reposicionamento dos códigos **`CST`** e
  **`cClassTrib`** na estrutura do XML e adequação de regras.
- **Itens 2.6/2.7 (Release 1) + NT 007 item 3:** novos fatos geradores na API
  de emissão (códigos **99.02 a 99.05**).
- **Item 2.3 (Release 1):** criação do grupo **`vAjusteBC`** (merge dos grupos
  `vDedRed` e `gReeRepRes`).
- **Item 2.9 (Release 2):** campo **`verCalcIBSCBS`** (versão da Calculadora de
  Tributos) na Sefin Nacional.
- **Item 2.10 (Release 2):** validação de endereços do tomador/adquirente e
  destinatário (regra específica para o subitem 17.05).
- **Item 2.11 (Release 2):** **reorganização das informações do destinatário na
  estrutura da DPS**.
- **Item 2.12 (Release 2):** refatoração do grupo de Comércio Exterior
  (**`comExt`**).
- **Item 2.13 (Release 2):** campo **`vAjusteBCIBSCBSComExt`** (ajustes da base
  de cálculo do IBS/CBS em comércio exterior).
- **Item 2.14 (Release 2):** identificação do município do evento em hipóteses
  específicas.
- **Item 2.15 (Release 3):** operações condominiais.
- **Item 2.17 (NT 009 v1.02, Release 3):** **série da DPS no ID/chave da
  NFS-e** — as 9 posições do código aleatório passam a ser formadas pela série
  da DPS + código alfanumérico de 4 posições.
- **Item 2.18 (NT 009 v1.02, Release 3):** novo grupo gerado pela Sefin Nacional
  para notas emitidas por **terceiros representantes** (representante legal,
  CNPJ de mesma raiz ou procuração eletrônica).
- **Anexo VII — `cIndOp` (Release 3):** nova tabela de códigos
  **`AnexoVII-IndOp_IBSCBS_v1.03.00`**, com vigência iniciando em 01/11/2026.

---

## 4. IBS/CBS — Reforma Tributária do Consumo (RTC)

- A **NT 004** introduziu os grupos IBS/CBS no leiaute (Anexo VI
  `LeiautesRN_RTC_IBSCBS` v1.01.03). Fonte RTC: disponível em Produção Restrita
  desde 10/12/2025 e em Produção a partir de 05/01/2026.
- A **NT 009 v1.02** (23/10/2026) traz o **Anexo VI
  `LeiautesRN_RTC_IBSCBS-v1.04.02`** e o **Anexo VII `IndOp_IBSCBS_v1.03.00`**
  (tabela `cIndOp`).
- **Obrigatoriedade de emissão com IBS/CBS** (Ato Conjunto RFB/CGIBS nº 7/2026,
  que altera o Ato Conjunto nº 4/2026):

  | Início | Operações |
  |---|---|
  | **01/01/2027** | Bens imateriais não enquadrados na lista da LC 116/2003; taxas/valores condominiais; locações/arrendamentos de bens móveis e imóveis; demais serviços residuais. |
  | **01/03/2027** | Plataformas digitais (LC 214/2025, art. 22); serviços de TI/streaming (subitens 1.03, 1.05, 1.09); transporte coletivo municipal (subitem 16.01). |

  Empresas do Simples Nacional seguem o mesmo escalonamento. Prazos já
  vigentes e inalterados: 01/10/2026 (serviços gerais sujeitos ao ISS da lista
  da LC 116/2003) e 03/08/2026 (NFS-e Via).

### 4.1 Regras aplicadas na NFSE-06 (consulta em 2026-12-19)

- **CST/cClassTrib fora do grupo detalhado** e **CST 400/410/820 sem
  `gIBSCBS`/`cIndOp`**: NT SE/CGNFS-e nº 009, item 2.16 (reposicionamento
  de CST e cClassTrib e adequação de regras), leiaute 1.02 com Anexo VI
  `LeiautesRN_RTC_IBSCBS-v1.04.02`; Releases 1–3 em produção desde
  **08/12/2026** (cronograma oficial das releases da NT 009, Portal
  NFS-e). A presença do grupo detalhado segue o indicador
  `ind_gIBSCBS` da tabela oficial de CST/cClassTrib: indicador 0 não
  informa o grupo; nos demais CST o indicador depende do `cClassTrib`,
  por isso a API recebe o detalhe explicitamente e não presume
  obrigatoriedade.
- **Destinatário na raiz da DPS** (`indDest`/`dest`, após o tomador):
  NT 009 item 2.11 (reorganização das informações do destinatário),
  mesma vigência; domínios de `indDest` no XSD oficial v1.02
  (`TSRTCIndDest`: 0 = destinatário é o tomador, 1 = outro destinatário).
- **P7 (`tribFed/piscofins`)**: segue sem regra oficial localizada para
  fato gerador de 2027; o grupo permanece opcional e presente só quando
  informado. O comportamento do validador será registrado no teste em
  Produção Restrita (depende da NFSE-08), sem assumir remoção nem
  zeramento.

---

## 5. Ambientes oficiais

| Ambiente | Papel | Referência |
|---|---|---|
| **Produção Restrita** | Homologação/testes (padrão de desenvolvimento do repo). Documentação em "Documentação Técnica (Homologação/testes)". | https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/producao-restrita |
| **Produção** | Emissão real. Documentação em "Documentação Atual (Produção)". | https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/documentacao-atual |

### Endpoints publicados (fonte: "Documentação Atual")

| Serviço | Leiaute 1.01 | Leiaute 1.02 |
|---|---|---|
| Sefin Nacional (emissão) | https://sefin.nfse.gov.br/SefinNacional/docs/index | https://sefin.nfse.gov.br/v2/docs/index |
| ADN (Ambiente de Dados Nacional) | https://adn.nfse.gov.br/docs/index.html | https://adn.nfse.gov.br/v2/docs/index.html |

> Esses são os endpoints de **Produção** publicados na página oficial.

### Transmissão em Produção Restrita (NFSE-08, consulta em 2026-12-19)

- Página oficial "APIs - Prod. Restrita e Produção"
  (https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/apis-prod-restrita-e-producao)
  publica a Sefin Nacional de Produção Restrita em
  `https://sefin.producaorestrita.nfse.gov.br/API/SefinNacional/docs/index`
  (documentação/Swagger). A base de emissão configurada é
  `https://sefin.producaorestrita.nfse.gov.br/SefinNacional`, com emissão
  síncrona em `POST /nfse`.
- Envelope da API do Emissor Público Nacional: JSON
  `{"dpsXmlGZipB64": "<DPS assinada UTF-8, GZip, Base64>"}` sobre mTLS com
  certificado A1 ICP-Brasil do prestador (mesmo certificado da assinatura,
  sem token/API key). Sucesso 201 com `tipoAmbiente`, `idDps`,
  `chaveAcesso`, `nfseXmlGZipB64` e `alertas`; rejeição preserva
  `erros[].codigo/descricao/complemento` oficiais.
- A Produção Restrita valida o leiaute 1.02 (NT 009) desde 08/12/2026 e
  `tpAmb` deve corresponder ao ambiente (2 = homologação).
- Pendente do primeiro teste real manual (certificado do operador, fora
  do repo): algoritmo de assinatura aceito (SHA1 × SHA256) e
  comportamento do validador para `tribFed/piscofins` (P7). Registrar o
  resultado aqui após o teste; até lá, nenhum dos dois é presumido.

### Consulta em Produção Restrita (NFSE-09, consulta em 2026-12-19)

- Manual dos Contribuintes — Guia de utilização das APIs do Emissor
  Público Nacional, v1.2 (out/2025), §1.3.2/§1.5.2: consulta da NFS-e em
  `GET /nfse/{chaveAcesso}` e consulta de eventos em
  `GET /nfse/{chaveAcesso}/eventos`, por tipo em
  `GET /nfse/{chaveAcesso}/eventos/{tipoEvento}` e específico em
  `GET /nfse/{chaveAcesso}/eventos/{tipoEvento}/{numSeqEvento}`.
  Chave de acesso com 50 posições; mensagens JSON e documento fiscal em
  XML gzip+base64, sobre mTLS com o A1 do ator da nota.
- Divergência registrada, sem presumir: integração observada na
  Produção Restrita real (28/09/2026) relata `405` em `GET .../eventos`
  e `404` em `GET .../eventos/{tipo}`, com sucesso só no caminho
  específico `.../eventos/{tipo}/{seq}` e resposta
  `eventos[].arquivoXml` em duplo base64 do gzip. Por isso a NFSE-09
  expõe só o evento específico e aceita `arquivoXml`/`eventoXmlGZipB64`;
  a coleção de eventos fica pendente de confirmação no primeiro teste
  real manual do operador. `404` é tratado como não encontrado,
  distinto de falha de comunicação.

### Cancelamento em Produção Restrita (NFSE-10, consulta em 2026-12-19)

- Registro de evento no Manual dos Contribuintes — Guia de utilização
  das APIs do Emissor Público Nacional (mesma família da consulta
  acima): `POST /nfse/{chaveAcesso}/eventos`, síncrono, corpo JSON
  `{"pedidoRegistroEventoXmlGZipB64": "<pedRegEvento assinado, gzip,
  base64>"}` sobre mTLS com o A1 do autor; sucesso 201 com
  `tipoAmbiente`, `versaoAplicativo`, `dataHoraProcessamento` e
  `eventoXmlGZipB64`; 400 para violação de regra de negócio, com
  `erros[].codigo/descricao` oficiais preservados.
- Estrutura do pedido no XSD oficial v1.02 versionado
  (`pedRegEvento_v1.02.xsd`/`tiposEventos_v1.02.xsd`, pacote de
  08/12/2026; Anexo II v1.02 na §6): `pedRegEvento versao="1.02"` =
  `infPedReg` + `ds:Signature` opcional; `infPedReg` com `tpAmb`
  (2 = homologação), `verAplic`, `dhEvento`, `CNPJAutor`/`CPFAutor`,
  `chNFSe` e o evento `e101101` (`xDesc` fixo "Cancelamento de
  NFS-e", `cMotivo`, `xMotivo`). `Id` do `infPedReg` segue o padrão
  `TSIdPedRegEvt`: `"PRE" + chaveAcesso (50) + tipo do evento (6)`,
  ou seja `PRE<chave>101101` no cancelamento.
- Motivo (`TSCodJustCanc`/`TSMotivo` no XSD): `cMotivo` 1 = erro na
  emissão, 2 = serviço não prestado, 9 = outros; `xMotivo` obrigatório
  de 15 a 255 caracteres.
- Prazo de cancelamento: nenhuma regra única nacional foi localizada
  em fonte oficial nesta consulta; a API não presume prazo — fora do
  prazo aplicável, a Sefin rejeita e o código oficial é preservado.
  Confirmar no primeiro teste real em Produção Restrita.

---

## 6. Artefatos oficiais da versão adotada (1.02)

| Artefato | Arquivo oficial | URL |
|---|---|---|
| Esquemas XSD 1.02 | `esquemas-xsd-v1.02-20261208.zip` (08/12/2026) | https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/documentacao-atual/esquemas-xsd-v1.02-20261208.zip |
| Esquemas XSD 1.01 | `esquemas-xsd-v1.01-20260209.zip` (09/02/2026) | https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/documentacao-atual/esquemas-xsd-v1.01-20260209.zip |
| Anexo I — DPS e NFS-e (1.02) | `anexo_i-sefin_adn-dps_nfse-snnfse-v1-02-20261210.xlsx` | https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/documentacao-atual/anexo_i-sefin_adn-dps_nfse-snnfse-v1-02-20261210.xlsx |
| Anexo I — DPS e NFS-e (1.01) | `anexo-i-sefin-adn-dps-nfse-snnfse-v1.01-20260209.xlsx` | https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/documentacao-atual/anexo-i-sefin-adn-dps-nfse-snnfse-v1.01-20260209.xlsx |
| Anexo II — Pedido de registro de evento (1.02) | `anexo-ii-sefin-adn-pedregevt-evt-snnfse-v1.02-20261208.xlsx` | https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/documentacao-atual/anexo-ii-sefin-adn-pedregevt-evt-snnfse-v1.02-20261208.xlsx |
| Anexo II — Pedido de registro de evento (1.01) | `anexo-ii-sefin-adn-pedregevt-evt-snnfse-v1.01-20260122.xlsx` | https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/documentacao-atual/anexo-ii-sefin-adn-pedregevt-evt-snnfse-v1.01-20260122.xlsx |

Anexos comuns aos dois ambientes (fonte: "Documentação Atual"): Anexo A
(Município IBGE/Países ISO2) v1.00; Anexo B (NBS2 — Lista de Serviço Nacional)
v1.01; Anexo C (IndOp IBSCBS) v1.01; Anexo III (CNC) v1.00; Anexo IV (ADN)
v1.00; Anexo V (Painel Administrativo Municipal) v1.00.

---

## 7. XSDs versionados no repositório

Os XSDs oficiais do leiaute **1.02** estão versionados em:

```
src/main/resources/xsd/nfse/v1.02/
```

- Origem e checksum registrados em
  [`src/main/resources/xsd/nfse/README.md`](../../../src/main/resources/xsd/nfse/README.md)
  (mesmo padrão do README de origem dos XSDs da NF-e).
- Arquivos **sem modificação** em relação ao pacote oficial
  `esquemas-xsd-v1.02-20261208.zip`.
- Namespace XML: `http://www.sped.fazenda.gov.br/nfse`.

---

## 8. Procedimento de incorporação de novas versões

1. Confirmar na fonte oficial (Portal NFS-e → Documentação técnica) a nova
   versão do leiaute e sua vigência (NT + cronograma de releases).
2. Baixar o pacote oficial de XSDs da nova versão e registrar **URL, data e
   SHA-256**.
3. Copiar os XSDs para um **novo subdiretório** `src/main/resources/xsd/nfse/vX.YY/`
   — **nunca sobrescrever** o diretório da versão anterior.
4. Atualizar `docs/fiscal/nfse-fontes.md` (versão adotada, vigência, diferenças)
   e o `README.md` do diretório de XSDs.
5. Registrar a transição no backlog e abrir PR com as evidências (critério de
   pronto do `AGENTS.md`).

---

## 9. A verificar (pendências explícitas — sem presunção)

| # | Pendência | Por quê | Responsável sugerido |
|---|---|---|---|
| 1 | **Data de desligamento/descontinuação do leiaute 1.01** (NT004+NT007) em Produção | Na data da consulta, 1.01 e 1.02 operam em paralelo; a fonte oficial não publica data final do 1.01. | Marcus / verificação no Portal NFS-e |
| 2 | **Algoritmo de assinatura e `piscofins` (P7) no validador** | Endpoint de Produção Restrita confirmado na NFSE-08 (§5); falta o primeiro envio real manual para fechar SHA1 × SHA256 e o comportamento do grupo `piscofins`. | Marcus / teste em Produção Restrita |
| 3 | **Quando cada emissor passa a ser obrigado ao leiaute 1.02** | Depende do cronograma do Ato Conjunto RFB/CGIBS nº 7/2026 e de comunicado do CGNFS-e; não há afirmação genérica de obrigatoriedade do 1.02 para todos. | Marcus / RFB-CGIBS |
| 4 | **Anexo VIII** (correlação NBS × `cClassTrib` × `cIndOp`) | O CGNFS-e marca o Anexo VIII como trabalho "em desenvolvimento", sem regras de negócio baseadas nele. | Marcus / CGNFS-e |
| 5 | **Regras de rejeição e códigos oficiais** (mensagens/erros de validação) | Só serão mapeadas quando forem necessárias (NFSE-12), sempre com a fonte do código/mensagem. | Tarefa futura com fonte |

---

### Assinatura XMLDSig da DPS (NFSE-07, consulta em 2026-12-19)

- Estrutura no XSD oficial v1.02 versionado: `TCDPS` = `infDPS` +
  `ds:Signature` opcional (`tiposComplexos_v1.02.xsd`), `infDPS` com
  atributo `Id` obrigatório. A assinatura é envelopada: `Signature`
  irmão de `infDPS`, `Reference URI="#<Id do infDPS>"`, transformações
  enveloped-signature + C14N 1.0, canonicalização C14N 1.0 e `KeyInfo`
  só com o certificado do assinante (EndCertOnly), sem prefixo `ds:`.
- Algoritmo: o padrão de assinatura descrito nos manuais de integração
  da NFS-e padrão nacional é RSA-SHA1 com digest SHA-1. Há integrações
  em produção usando RSA-SHA256/SHA-256, e a página oficial
  "Documentação Atual" (gov.br/nfse, modificada em 18/12/2026) não
  expõe o texto do manual de assinatura para confirmar um único
  algoritmo. Decisão registrada: padrão `SHA1` (manual) com `SHA256`
  como opção explícita de configuração
  (`nfse.assinatura.algoritmo`), sem presumir aceitação — confirmar em
  Produção Restrita na NFSE-08 e registrar aqui o resultado.
- Certificado: A1 ICP-Brasil do prestador (ou matriz/CPF conforme o
  perfil), só via ambiente/cofre; nunca no repo.

## 10. Limites desta tarefa

- Nenhum endpoint, código, regra de rejeição, alíquota ou comportamento fiscal
  foi **implementado** aqui; esta tarefa apenas registra as fontes e versiona os
  XSDs.
- **Nenhuma alteração foi feita em código, testes ou documentação de NF-e**.
- Ambiente de desenvolvimento padrão: **homologação (Produção Restrita)**.
  Produção apenas com autorização explícita do Marcus, registrada em tarefa.

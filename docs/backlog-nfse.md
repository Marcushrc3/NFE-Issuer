# Backlog NFS-e nacional

Backlog priorizado e executável para implementar a emissão de **NFS-e
nacional** neste repositório. Decisão do Marcus (2026-12-10): **foco em
NFS-e; NF-e pausada** — sem refatorações oportunistas no código de NF-e.

Regras de execução: [`AGENTS.md`](../AGENTS.md). Uma tarefa por vez, branch +
PR, fonte oficial para toda regra fiscal, XSD + golden XML + testes
obrigatórios, segredos/certificados fora do repo e fora do alcance da LLM.

> **Aviso de precisão:** endpoints, códigos e regras só são afirmados aqui
> quando já registrados com fonte. Onde depender de confirmação oficial ou
> municipal, a tarefa é de **verificação com fonte** — não implemente por
> suposição.

## Como usar

1. Pegue a primeira tarefa marcada **PRONTA** (ou a próxima desbloqueada).
2. Crie branch a partir da `main`, implemente só aquela tarefa.
3. Abra PR com as evidências do critério de pronto do `AGENTS.md`.
4. Após o merge, marque a tarefa aqui e destrave a seguinte.

---

## Regra transversal — arquitetura de troca de versão do leiaute

Decisão da **NFSE-02** (registro completo em
[`docs/fiscal/nfse-escopo.md`](fiscal/nfse-escopo.md)). Vale para **todas** as
tarefas de NFS-e que gerem ou validem XML:

- **DPS canônica separada dos leiautes** — o domínio não conhece XML, JAXB,
  HTTP nem versão de leiaute.
- **Um adaptador por versão, mesma interface** — cada leiaute implementa a
  mesma porta (ex.: `NfseLayoutPort` com `gerarXml(dps)`, `validar(xml)` e
  `versao()`); `1.02` como implementação ativa e `1.01` como rollback.
- **Versão ativa por configuração** — `nfse.layout.version=1.02` (rollback
  `1.01`).
- **Ambiente por configuração, URL por versão/ambiente** — nenhum endpoint
  hardcoded; URLs só com fonte oficial.
- **XSDs por pasta versionada** — `src/main/resources/xsd/nfse/vX.YY/`, sem
  sobrescrever versão anterior.
- **Um XML dourado por versão** — golden files independentes por leiaute.
- **Nenhuma regra fiscal no controller/serviço principal** e **nenhum `if` de
  versão fora do registro de adaptadores** — o código recebe o `NfseLayoutPort`
  ativo por injeção.

---

## Fase 0 — Escopo e fontes

### NFSE-01 — Fontes oficiais e versionamento de leiaute/XSD ✅ PRONTA

- **Objetivo:** criar a base documental fiscal da NFS-e: inventário das fontes
  oficiais (Receita Federal / Comitê Gestor da NFS-e), versão vigente do
  leiaute e dos XSDs, NTs aplicáveis (incl. NT 009 / IBS-CBS, leiaute 1.02) e
  como novas versões serão incorporadas sem sobrescrever as anteriores.
- **Dependências:** nenhuma.
- **Critérios de aceite:**
  - [ ] `docs/fiscal/nfse-fontes.md` com cada fonte: órgão, título, URL
        oficial, versão, data de publicação/vigência e data da consulta.
  - [ ] Versão de leiaute/XSD adotada registrada explicitamente, com o que
        muda em relação à anterior quando houver transição (ex.: 1.01 × 1.02).
  - [ ] XSDs oficiais da versão adotada versionados no repo (ou procedimento
        reproduzível de obtenção + checksum, se a licença/origem exigir),
        com README de origem igual ao padrão já usado nos XSDs da NF-e.
  - [ ] Nenhum endpoint, código ou regra afirmado sem fonte; lacunas viram
        itens "a verificar" com responsável sugerido.
  - [ ] Nenhuma alteração em código de NF-e.
- **Prompt sugerido para a LLM do VS Code:**

  > Leia `AGENTS.md` e execute apenas a tarefa NFSE-01 de
  > `docs/backlog-nfse.md`, em branch própria a partir da `main`. Pesquise
  > somente fontes oficiais da NFS-e nacional (Receita Federal / Comitê
  > Gestor), registre versão e vigência de leiaute, XSDs e NTs aplicáveis
  > (incl. NT 009/IBS-CBS leiaute 1.02) em `docs/fiscal/nfse-fontes.md` e
  > versione os XSDs oficiais seguindo o padrão de origem já usado nos XSDs
  > da NF-e. Não invente endpoint nem regra: o que não for confirmado vira
  > item "a verificar". Não toque no código de NF-e. Rode `mvn test` e abra
  > PR com as evidências do critério de pronto.

- **Pendências de verificação registradas (NFSE-01, 2026-12-10):**
  ver `docs/fiscal/nfse-fontes.md` §9. Em resumo:
  1. Data de desligamento do leiaute 1.01 (NT004+NT007) em Produção — não
     publicada na fonte oficial; 1.01 e 1.02 operam em paralelo.
  2. Endpoint de Produção Restrita confirmado na NFSE-08 (ver
     `docs/fiscal/nfse-fontes.md` §5).
  3. Obrigatoriedade do leiaute 1.02 por emissor — depende do cronograma do
     Ato Conjunto RFB/CGIBS nº 7/2026.
  4. Anexo VIII (NBS × cClassTrib × cIndOp) — marcado "em desenvolvimento".
  5. Códigos/mensagens de rejeição — a mapear em tarefa futura, com fonte.

### NFSE-02 — Decisão de escopo e ambiente

- **Objetivo:** registrar as decisões que só o Marcus (com confirmação
  oficial/municipal) pode tomar: município(s) de emissão e situação de
  convênio/adesão à NFS-e nacional, ambiente inicial (homologação), perfil do
  prestador e quais operações entram no MVP (emissão, consulta, cancelamento).
- **Dependências:** NFSE-01.
- **Critérios de aceite:**
  - [ ] `docs/fiscal/nfse-escopo.md` com as decisões, data e fonte de cada
        confirmação (município/convênio verificados em fonte oficial).
  - [ ] Pendências que dependem do Marcus listadas como perguntas objetivas,
        sem bloquear as fases seguintes que não dependem delas.
  - [ ] MVP delimitado: o que entra e o que fica explicitamente fora.

## Fase 1 — Domínio e XML (sem transmissão)

### NFSE-03 — Modelo de domínio DPS/NFS-e

- **Modularidade (NFSE-02):** este modelo é a **DPS canônica** da regra
  transversal — única, sem XML/XSD, consumida pelos adaptadores de leiaute
  (`NfseLayoutPort`), com `v1.02` primeiro e `v1.01` como segundo adaptador
  (rollback).
- **Objetivo:** modelar o domínio da DPS/NFS-e (prestador, tomador, serviço,
  valores, tributação) separado do domínio da NF-e, sem conceitos de
  XML/JAXB/HTTP e sem cálculo fiscal inventado: valores explícitos ou
  derivados apenas de regra com fonte registrada.
- **Dependências:** NFSE-01, NFSE-02 (escopo mínimo).
- **Critérios de aceite:**
  - [x] Agregado e value objects com invariantes testadas (obrigatoriedade,
        formatos e limites conforme leiaute vigente).
  - [x] Nenhum acoplamento com classes de NF-e; compartilhamento só de
        infraestrutura comum, justificado no PR.
  - [x] Testes unitários das invariantes; suíte completa verde.
  - Implementado em `com.example.nfse.domain.Dps` (records aninhados,
    `tribFed/piscofins` opcional conforme P7) com `DpsTest`. Próximo passo
    para testar o XML: NFSE-05 (geração/validação XSD) e NFSE-04
    (`POST /api/v1/nfse/xml`).

### NFSE-04 — API de emissão `XML_ONLY`

- **Modularidade (NFSE-02):** o controller/serviço principal não contém
  regra fiscal nem `if` de versão; a versão ativa vem de
  `nfse.layout.version` e o XML é gerado pelo adaptador registrado
  (`NfseLayoutPort`), `v1.02` primeiro e `v1.01` como rollback.
- **Objetivo:** endpoint REST que recebe o pedido de emissão, monta o domínio
  e devolve o XML da DPS gerado e validado, sem assinar nem transmitir
  (mesmo padrão `XML_ONLY` já usado na NF-e).
- **Contrato público (decisão do Marcus em 2026-12-17; detalhe e exemplo em
  `docs/fiscal/nfse-escopo.md` §6.9):**
  - Endpoints: `POST /api/v1/nfse/xml` (`XML_ONLY` inicial, sem assinar nem
    transmitir); `POST /api/v1/nfse/emissoes` (etapa posterior, mesmo payload,
    assina e transmite); `GET /api/v1/nfse/{chaveAcesso}` (consulta);
    `POST /api/v1/nfse/{chaveAcesso}/cancelamentos` (código e motivo).
  - O POST recebe JSON canônico, sem tags XML e sem versão de leiaute no
    payload, com `referenciaExterna`, `tomador`
    (`tipoDocumento`/`documento`/`nome`/`email`), `servico`
    (`codigoTributacaoNacional`, `codigoTributacaoMunicipal`, `descricao`,
    `codigoMunicipioPrestacao`, `dataPrestacao`), `valores` (`valorServico`,
    `descontoIncondicionado`, `valorDeducoes`) e `tributacao` (`iss` com
    `retido`/`aliquota`; `ibsCbs` com `cst`/`cClassTrib`). Nomes finais são
    validados contra o XSD na NFSE-03/05; valores fiscais são explícitos, sem
    cálculo inventado.
  - Prestador e certificado A1 não vão no POST: no MVP o prestador é
    configurado no servidor e o certificado fica em cofre/ambiente; futuro
    multi-prestador só via `prestadorId` de cadastro interno. Número/série da
    DPS são gerados pelo servidor; o cliente envia `referenciaExterna` e, na
    emissão, o header `Idempotency-Key`.
  - Versão do leiaute é configuração, não payload:
    `nfse.layout.version=1.02` (rollback `1.01`),
    `nfse.ambiente=PRODUCAO_RESTRITA` e
    `nfse.layout.allow-request-override=false`. O header opcional
    `X-Nfse-Layout-Version` só funciona como override de teste/rollback, com
    valores suportados e se habilitado; desligado em produção por padrão.
    Ambiente é somente por configuração, nunca parâmetro da requisição. A
    resposta sempre informa `layoutVersion` e `ambiente` usados.
- **Dependências:** NFSE-03, NFSE-05.
- **Critérios de aceite:**
  - [x] Contrato público acima implementado para `POST /api/v1/nfse/xml`,
        incluindo resposta com `layoutVersion` e `ambiente` usados.
  - [x] DTOs com Bean Validation e `ErrorResponse` padronizado.
  - [x] Campo informado e não suportado é rejeitado explicitamente.
  - [x] Override `X-Nfse-Layout-Version` rejeitado quando desabilitado ou com
        versão não suportada; ambiente não é aceito como parâmetro da
        requisição.
  - [x] Swagger/OpenAPI documentando o endpoint e os enums aceitos.
  - [x] Testes de controller e de fluxo `XML_ONLY` ponta a ponta.

  - Implementado: `POST /api/v1/nfse/xml` (`NfseXmlController` +
    `NfseXmlService` + `NfseConfiguration`), prestador/versão/ambiente por
    configuração `nfse.*` com defaults fictícios para teste local,
    número/série gerados no servidor, campo desconhecido rejeitado e
    curl de teste no `README.md`. Sem assinar, transmitir ou persistir.
    Próximo passo: NFSE-06 (IBS/CBS detalhado) e NFSE-07 (assinatura).

### NFSE-05 — Geração do XML da DPS + validação XSD + golden files

- **Modularidade (NFSE-02):** geração/validação vivem no adaptador da
  versão (`NfseLayoutPort.gerarXml/validar`), XSD na pasta versionada da
  versão e **um XML dourado por versão**; `v1.02` primeiro, `v1.01` como
  segundo adaptador (rollback), sem tocar nas versões antigas.
- **Objetivo:** gerar o XML da DPS na ordem exata do leiaute vigente, validar
  contra o XSD oficial versionado e travar o resultado com golden files.
- **Dependências:** NFSE-01 (XSDs), NFSE-03.
- **Critérios de aceite:**
  - [x] Mapeamento domínio → XML completo para o escopo do MVP, sem perda
        silenciosa de campo.
  - [x] Validação XSD local antes de qualquer retorno/transmissão; erro de
        schema vira erro de cliente classificado, não 500 genérico.
  - [x] Golden XMLs dos cenários principais em `src/test/resources/golden/`,
        com teste que acusa qualquer mudança de saída.
  - [x] Parsing endurecido (XXE/DOCTYPE rejeitados) onde houver leitura de XML.
  - Implementado: `NfseLayoutPort` + `NfseLayoutV102Adapter` (geração na
    ordem do XSD, validação local, DOCTYPE/XXE rejeitados), golden
    `src/test/resources/golden/nfse/dps-v1.02.xml` e testes focados.
    Ajustes mínimos na canônica exigidos pelo XSD: CST no grupo
    `piscofins` e `cTribMun` com 3 dígitos. Próximo passo: NFSE-04
    (`POST /api/v1/nfse/xml`) para testar a emissão do XML.

### NFSE-06 — IBS/CBS na DPS (NT 009, leiaute 1.02)

- **Objetivo:** implementar os campos de IBS/CBS conforme a NT 009 no leiaute
  1.02, reconfirmando cada regra na fonte oficial registrada na NFSE-01.
- **Dependências:** NFSE-01, NFSE-05.
- **Critérios de aceite:**
  - [x] `CST` e `cClassTrib` posicionados em `trib` (fora de `gIBSCBS`),
        conforme o leiaute 1.02.
  - [x] CSTs 400, 410 e 820 tratados conforme o indicador oficial de
        exigência do grupo `gIBSCBS` (sem assumir obrigatoriedade).
  - [x] Destinatário (`indDest`/`dest`) na raiz da DPS, após o tomador,
        conforme o leiaute 1.02.
  - [x] Golden XMLs cobrindo: com IBS/CBS, CST 400/410/820 e destinatário.
  - [ ] Desligamento do PIS/Cofins (pendência P7 em
        `docs/fiscal/nfse-escopo.md` §8): a regra do validador para
        `tribFed/piscofins` em fato gerador de 2027 ainda não foi localizada
        em fonte oficial — não assumir remoção nem zeramento. Golden XMLs
        com e sem `piscofins` (grupo opcional na DPS canônica, NFSE-03) e
        teste em Produção Restrita registrando o comportamento do validador.
  - [x] Fonte, versão e vigência citadas no PR e em `docs/fiscal/`.
  - Implementado: detalhe IBS/CBS explícito na DPS canônica e no payload
    (`codigoIndicadorOperacao`, `usoConsumoPessoal`, `detalhe` com crédito
    presumido, tributação regular e diferimento), destinatário opcional e
    `pisCofins` opcional exposto no payload. CST 400/410/820 rejeita
    detalhe/`cIndOp` (`ind_gIBSCBS=0`); nos demais CST a presença do
    detalhe é explícita do cliente, sem presumir a tabela de
    classificação. Golden novo
    `dps-v1.02-ibscbs-detalhe.xml` (com detalhe, destinatário e
    `piscofins`); golden anterior segue sem `piscofins`. Pendente só o
    teste do comportamento do validador em Produção Restrita (P7), que
    depende da NFSE-08. Próximo passo: NFSE-07 (assinatura).

## Fase 2 — Assinatura e transmissão (homologação)

### NFSE-07 — Assinatura XMLDSig da DPS

- **Objetivo:** assinar o XML da DPS com certificado A1 seguindo os
  parâmetros oficiais da NFS-e (confirmar algoritmo/transformações na fonte;
  não presumir que são idênticos aos da NF-e).
- **Dependências:** NFSE-05.
- **Critérios de aceite:**
  - [x] Credenciais só via ambiente/cofre; certificado de teste apenas
        autoassinado e marcado como test-only.
  - [x] XML assinado validado contra o XSD completo.
  - [x] Sem configuração de assinatura, erro controlado e explícito.
  - Implementado: `NfseDpsSigner` (enveloped, `Signature` irmão de
    `infDPS` sem prefixo, `Reference URI="#Id"`, transforms
    enveloped + C14N 1.0, `KeyInfo` EndCertOnly) e
    `NfseXmlService.gerarXmlAssinado`, que valida o XML assinado contra
    o XSD completo da versão. A1 (PKCS#12) só via
    `nfse.assinatura.certificado-path/senha` (ambiente/cofre); sem
    configuração, erro controlado e o `XML_ONLY` segue sem assinar.
    Algoritmo padrão do manual: RSA-SHA1/SHA-1; RSA-SHA256/SHA-256 é
    opção explícita (`nfse.assinatura.algoritmo=SHA256`) porque há
    divergência entre fontes — confirmar qual a Sefin aceita em
    Produção Restrita na NFSE-08 (fontes em
    `docs/fiscal/nfse-fontes.md` §9). Certificado de teste autoassinado
    test-only já versionado (`src/test/resources/testcert/nfe-test.p12`).
    Próximo passo: NFSE-08 (transmissão em homologação).

### NFSE-08 — Transmissão em homologação

- **Objetivo:** adaptador de transmissão para o ambiente de homologação da
  NFS-e nacional (endpoint e protocolo **confirmados na fonte oficial** na
  NFSE-01/02; nada de endpoint chutado), com mapeamento estruturado do
  resultado: autorizada, rejeitada ou em processamento — nunca fabricar
  autorização.
- **Dependências:** NFSE-02, NFSE-07.
- **Critérios de aceite:**
  - [x] Transmissão opt-in por configuração; padrão desligado.
  - [x] TLS com validação de certificado ativa (cadeia oficial quando
        aplicável), sem bypass.
  - [x] Testes de integração contra mock local com respostas gravadas
        (fixtures); teste real de homologação manual e documentado.
  - [x] Rejeições mapeadas com código e mensagem oficiais preservados.
  - Implementado: `NfseSefinClient` (mTLS com o A1 do servidor, trust
    manager padrão da JVM, `POST {base}/nfse` com `dpsXmlGZipB64`) e
    `POST /api/v1/nfse/emissoes` com o mesmo payload canônico +
    `Idempotency-Key`, restrito a `PRODUCAO_RESTRITA` e desligado por
    padrão (`nfse.transmissao.enabled`). Resultado estruturado
    AUTORIZADA/REJEITADA/EM_PROCESSAMENTO/FALHA_COMUNICACAO, sem fabricar
    autorização; idempotência mínima em memória (persistência NFSE-11).
    Teste real manual documentado no README (certificado só por
    ambiente/cofre); confirmar no primeiro envio o algoritmo de
    assinatura aceito (SHA1 × SHA256) e o comportamento do `piscofins`
    (P7), registrando o resultado em `docs/fiscal/nfse-fontes.md`.
    Próximo passo: NFSE-09 (consulta).

### NFSE-09 — Consulta de NFS-e e de eventos

- **Objetivo:** consultar a NFS-e emitida e seus eventos pelo identificador
  oficial, com o mesmo rigor de fonte/endpoint da NFSE-08.
- **Dependências:** NFSE-08.
- **Critérios de aceite:**
  - [x] Consulta opt-in, resultado estruturado e testado com fixtures.
  - [x] Não encontrado × erro de comunicação distinguidos explicitamente.
  - Implementado: `GET /api/v1/nfse/{chaveAcesso}` e
    `GET /api/v1/nfse/{chaveAcesso}/eventos/{tipoEvento}/{numSeqEvento}`
    sobre `NfseSefinClient` (mTLS A1, mesma base/configuração da NFSE-08,
    só Produção Restrita). Status `ENCONTRADA`/`NAO_ENCONTRADA`/
    `SEM_PERMISSAO`/`FALHA_COMUNICACAO`, XML decodificado e erros oficiais
    preservados. A coleção `GET .../eventos` do manual não é exposta:
    Produção Restrita observada responde 405 sem tipo/sequencial
    (fontes §5); confirmar no primeiro teste real. Próximo passo:
    NFSE-10 (cancelamento).

### NFSE-10 — Cancelamento e eventos

- **Objetivo:** solicitar cancelamento (e demais eventos do MVP definidos na
  NFSE-02) seguindo o fluxo oficial vigente, com registro do resultado.
- **Dependências:** NFSE-08, NFSE-09.
- **Critérios de aceite:**
  - [x] Regras de prazo/motivo apenas com fonte oficial registrada.
  - [x] Evento assinado/validado como o leiaute exigir; fixtures de aceite e
        de rejeição cobertas por teste.
  - Implementado: `POST /api/v1/nfse/{chaveAcesso}/cancelamentos` só com
    `codigoMotivo` (1/2/9) e `motivo` (15–255), campo desconhecido
    rejeitado; pedido de evento 101101 no leiaute 1.02 gerado, validado
    contra `pedRegEvento_v1.02.xsd`, assinado no `infPedReg` com o A1 do
    servidor e registrado via `POST {base}/nfse/{chaveAcesso}/eventos`
    (JSON `pedidoRegistroEventoXmlGZipB64`, mTLS, opt-in, só Produção
    Restrita). Status `REGISTRADO`/`REJEITADA`/`FALHA_COMUNICACAO`, sem
    fabricar aceite e com erros oficiais preservados. Prazo de
    cancelamento não é presumido: rejeição fora do prazo vem da
    Sefin/município (fontes §5). Kit de teste pronto em
    `exemplos/nfse-producao-restrita/` (JSONs de emissão/cancelamento +
    scripts bash/PowerShell com confirmação antes de emitir/cancelar).
    Próximo passo: NFSE-11 (persistência/idempotência).

## Fase 3 — Operação confiável

### NFSE-11 — Persistência, idempotência, numeração e auditoria

- **Objetivo:** persistir emissões, XML enviado/autorizado, protocolos e
  eventos; garantir idempotência por chave do cliente e numeração segura da
  DPS sem duplicidade sob concorrência; trilha de auditoria de cada transição
  de estado.
- **Dependências:** NFSE-04 (pode começar em paralelo à Fase 2).
- **Critérios de aceite:**
  - [ ] Reenvio com a mesma chave de idempotência não emite duas notas.
  - [ ] Numeração sem duplicidade testada sob concorrência.
  - [ ] XML autorizado e protocolo recuperáveis para consulta/DANFSe.
  - [ ] Migrações versionadas; nenhum dado real em fixture.

### NFSE-12 — Rejeições, retries e reconciliação

- **Objetivo:** classificar rejeições (corrigível pelo cliente × transitória ×
  definitiva), aplicar retry apenas onde for seguro (sem risco de emissão
  duplicada) e reconciliar estados incertos via consulta antes de reenviar.
- **Dependências:** NFSE-08, NFSE-11.
- **Critérios de aceite:**
  - [ ] Matriz de classificação documentada com fonte dos códigos.
  - [ ] Timeout de transmissão nunca gera reemissão cega: consulta primeiro.
  - [ ] Testes cobrindo rejeição, timeout e reconciliação.

### NFSE-13 — DANFSe

- **Objetivo:** gerar o DANFSe a partir do XML autorizado, seguindo o leiaute
  oficial vigente do documento auxiliar (versão e fonte registradas).
- **Dependências:** NFSE-11.
- **Critérios de aceite:**
  - [ ] Geração determinística a partir do XML persistido, com teste de
        conteúdo (campos-chave presentes).
  - [ ] Bloco IBS/CBS conforme a versão vigente do DANFSe, com fonte citada.

## Fase 4 — Qualidade e produção

### NFSE-14 — CI

- **Objetivo:** pipeline de CI rodando build, testes e validação dos golden
  XMLs em todo PR, com o resultado visível antes do merge.
- **Dependências:** nenhuma (pode ser antecipada se o Marcus quiser).
- **Critérios de aceite:**
  - [ ] `mvn test` completo no CI, sem segredos e sem rede externa além das
        dependências.
  - [ ] PR com CI vermelho não é mergeável (regra registrada; branch
        protection é decisão do Marcus).

### NFSE-15 — Observabilidade e segurança

- **Objetivo:** logs estruturados sem dado sensível, métricas de emissão/
  rejeição/latência, health checks e revisão de segurança (segredos, TLS,
  parsing de XML, dependências).
- **Dependências:** NFSE-08, NFSE-11.
- **Critérios de aceite:**
  - [ ] Nenhum certificado, senha ou dado pessoal completo em log.
  - [ ] Checklist de segurança executado e registrado no PR.

### NFSE-16 — Prontidão para produção

- **Objetivo:** checklist final para sair da homologação: confirmações
  oficiais/municipais, certificado, ambiente, monitoramento, plano de
  contingência operacional e autorização explícita do Marcus.
- **Dependências:** NFSE-08 a NFSE-15.
- **Critérios de aceite:**
  - [ ] Checklist completo e assinado pelo Marcus antes de qualquer emissão
        em produção.
  - [ ] Nenhuma credencial de produção no repo ou em prompt.

---

## Fora de escopo por enquanto

- NF-e (pausada; retomar só com decisão do Marcus).
- NFC-e e Simples Nacional.
- Cálculo tributário completo além do que o leiaute exigir e a fonte
  confirmar; regra nova entra como tarefa própria com fonte.

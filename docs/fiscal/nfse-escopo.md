# NFS-e nacional — Decisão de escopo e ambiente

> Documento de decisões da tarefa **NFSE-02** de
> [`docs/backlog-nfse.md`](../backlog-nfse.md).
>
> Regra inegociável deste repositório: **nenhuma afirmação fiscal sem fonte
> oficial.** O que não puder ser confirmado em fonte oficial fica registrado
> como **pendência**, nunca como especificação.
>
> **Data:** 2026-12-11. **Fontes oficiais consultadas:** 2026-12-11.
> **Complemento:** 2026-12-17 — fonte municipal do Rio (§2.3) e item de
> atenção NT 008 v1.03/DANFSe (§9), sem alterar as decisões registradas.

---

## 1. Decisões do Marcus (2026-12-11)

| Decisão | Valor |
|---|---|
| **Município de emissão do MVP** | Rio de Janeiro (RJ) |
| **Escopo do MVP** | Emissão, consulta e cancelamento de NFS-e |
| **Ambiente inicial** | **Produção Restrita** (homologação) — padrão de desenvolvimento |
| **Segundo ambiente** | **Produção** — ativado apenas por configuração |

> Produção só é usada com **autorização explícita do Marcus registrada em
> tarefa**, conforme `AGENTS.md`. O padrão de desenvolvimento é homologação.

---

## 2. Situação de convênio/adesão à NFS-e nacional (com fonte oficial)

**Conclusão:** o município do Rio de Janeiro está **conveniado e ativo** na
plataforma NFS-e nacional.

### 2.1 Fonte oficial 1 — página "Monitoramento das Adesões à NFS-e"

- **Órgão:** Comitê Gestor da NFS-e (CGNFS-e) / Receita Federal.
- **Título:** Monitoramento das Adesões à NFS-e.
- **URL:** https://www.gov.br/nfse/pt-br/municipios/monitoramento-adesoes
- **Data da consulta:** 2026-12-11.
- **Afirmações da página:**
  - A plataforma nacional da NFS-e conta com a adesão de **todos os 5.571
    entes federados**.
  - Isso representa **100% da população brasileira**, **100% da arrecadação
    nacional de serviços**, a **adesão de todas as capitais brasileiras** e a
    adesão de **todos os municípios com mais de 500 mil habitantes**.
  - A página disponibiliza a lista oficial de municípios conveniados
    (tabela `.xlsx`).

### 2.2 Fonte oficial 2 — lista de municípios aderentes (`.xlsx`)

- **Órgão:** CGNFS-e / Receita Federal.
- **Título:** Lista de municípios conveniados que participam da plataforma
  NFS-e.
- **Arquivo:** `municipios-aderentes-20261124.xlsx` (24/11/2026).
- **URL:** https://www.gov.br/nfse/pt-br/municipios/monitoramento-adesoes/municipios-aderentes-20261124.xlsx
- **Data da consulta:** 2026-12-11.
- **Linha "RIO DE JANEIRO" verificada no arquivo oficial:**

  | Coluna | Valor |
  |---|---|
  | Região | Sudeste |
  | UF | RJ |
  | NomeMunicipio | RIO DE JANEIRO |
  | CNPJ | 42498733000148 |
  | **StatusConvenioSEFIN** | **Conveniado Ativo** |
  | AderenteAmbienteNacional | Sim |
  | AderenteEmissorNacional | Sim |
  | AderenteMAN | Não |
  | AtivoNaBase | Sim |
  | AtivoUltimoPeriodo | Sim |
  | População | 6.729.894 |
  | Situação | Ativo |
  | Publicação | 30/09/2022 |
  | Início de Vigência | 01/01/2026 |

> Observação: os valores das colunas "Publicação" (30/09/2022) e "Início de
> Vigência" (01/01/2026) são reproduzidos **como constam** na lista oficial,
> sem interpretação além do que o próprio arquivo publica. O significado
> operacional exato de cada data para o emissor (ex.: início da obrigação de
> emitir em produção) permanece sujeito a confirmação quando for necessário
> operar em Produção.

### 2.3 Fonte oficial municipal — emissão exclusiva no padrão nacional

- **Órgão:** Secretaria Municipal de Fazenda do Rio de Janeiro.
- **Título:** Emissão do ISS na Prefeitura do Rio terá mudança a partir de
  1º de janeiro de 2026.
- **URL:** https://fazenda.prefeitura.rio/noticias/emissao-do-iss-na-prefeitura-do-rio-tera-mudanca-a-partir-de-1o-de-janeiro-de-2026/
- **Data da consulta:** 2026-12-17.
- **Afirmações da página:** desde **01/01/2026**, os contribuintes do ISS
  estabelecidos no município emitem a NFS-e **exclusivamente no padrão
  nacional**, pelo Emissor Nacional (gov.br/nfse); a Nota Carioca permanece
  apenas para consulta, inclusão, cancelamento e substituição de notas de
  competências até dezembro de 2025. A página indica ainda o portal
  municipal da transição (https://nfsenacional.prefeitura.rio/), com
  manuais e acesso ao ambiente de testes.
- **Consequência para o MVP:** o canal de emissão do Rio é o ambiente
  nacional (Sefin Nacional/ADN), não um webservice municipal próprio; não
  há integração com a Nota Carioca no MVP.

---

## 3. Ambiente inicial

- **Produção Restrita** é o ambiente inicial e o padrão de desenvolvimento
  (regra do `AGENTS.md`). Documentação oficial em "Documentação Técnica
  (Homologação/testes)" — ver `nfse-fontes.md` §5.
- **Produção** é o segundo ambiente, ativado **apenas por configuração**, com
  autorização explícita do Marcus.
- A configuração de ambiente é por propriedade externa (ver §6), com **URL por
  versão/ambiente** — nunca hardcoded.
- O **endpoint de Produção Restrita da Sefin Nacional v1.02** segue como
  pendência de verificação registrada na NFSE-01 (`nfse-fontes.md` §9, item 2):
  deve ser confirmado na página de homologação antes da NFSE-08.

---

## 4. Perfil do prestador

O perfil do prestador **ainda não foi definido pelo Marcus** e, por isso,
está registrado como **pendência** (ver §8). Nenhum dado de prestador é
presumido aqui. Até que seja confirmado:

- Nenhum CNPJ, CNAE, regime tributário, código de serviço ou alíquota entra no
  repo;
- A emissão em homologação pode usar **dados fictícios claramente
  identificados** (regra do `AGENTS.md`), nunca dados reais de contribuinte.

---

## 5. MVP delimitado

### Entra no MVP

| Operação | O que cobre | Tarefa(s) no backlog |
|---|---|---|
| **Emissão** | Gerar a DPS canônica → gerar XML do leiaute → validar contra o XSD → assinar → transmitir (homologação) → persistir resultado | NFSE-03, 04, 05, 07, 08 |
| **Consulta** | Consultar a NFS-e emitida (e seus eventos) pelo identificador oficial | NFSE-09 |
| **Cancelamento** | Solicitar cancelamento conforme o fluxo oficial vigente, com registro do resultado | NFSE-10 |

### Fica explicitamente fora do MVP

- **NF-e** (pausada — decisão do Marcus em 2026-12-10).
- **NFC-e** e tratamento específico de **Simples Nacional**.
- **Outros municípios** além do Rio de Janeiro.
- **Cálculo tributário automático** além do que o leiaute exigir e a fonte
  confirmar; valores são explícitos ou derivados apenas de regra com fonte
  registrada (NFSE-03).
- **Emissão em Produção** sem autorização explícita do Marcus registrada em
  tarefa.
- **Eventos além do cancelamento** (qualquer outro pedido de registro de
  evento).
- **DANFSe** (etapa posterior — NFSE-13).
- **NFS-e Via / Emissor Nacional web** — este repositório atua como emissor via
  API, não implementa a plataforma.

---

## 6. Decisão de arquitetura — troca de versão do leiaute (regra transversal)

Decisão registrada nesta tarefa e reproduzida como regra transversal no
backlog. Objetivo: **suportar leiautes em paralelo (1.01 e 1.02) sem acoplar o
domínio a uma versão específica e sem espalhar lógica de versão pelo código.**

### 6.1 DPS canônica separada dos leiautes

- O domínio modela uma **DPS canônica** (prestador, tomador, serviço, valores,
  tributação) **sem** conceitos de XML, JAXB, HTTP ou número de versão de
  leiaute.
- Cada versão de leiaute é um **adaptador** que converte a DPS canônica no XML
  daquela versão e valida contra o XSD daquela versão.

### 6.2 Um adaptador por versão, mesma interface

- Cada versão implementa a **mesma interface** (port), por exemplo:

  ```java
  public interface NfseLayoutPort {
      String versao();                      // ex.: "1.02" ou "1.01"
      String gerarXml(Dps dps);             // DPS canônica -> XML do leiaute
      ResultadoValidacao validar(String xml); // valida contra o XSD da versão
  }
  ```

  *(Assinatura conceitual — não implementada nesta tarefa.)*

- Implementações previstas: `NfseLayoutV102Adapter` e `NfseLayoutV101Adapter`
  (rollback), cada uma com seus próprios mapeamentos e XSD.

### 6.3 Versão ativa por configuração

- Propriedade `nfse.layout.version=1.02` define a versão ativa.
- `1.01` permanece disponível como **rollback** por configuração.
- A seleção do adaptador acontece **apenas no registro de adaptadores**
  (registry), nunca por `if` espalhado no código.

### 6.4 Ambiente por configuração, com URL por versão/ambiente

- Ambiente (Produção Restrita / Produção) por propriedade externa.
- **URL por versão/ambiente** (ex.: `nfse.transmission.producao-restrita.v1.02.url`,
  `nfse.transmission.producao.v1.02.url`), preenchidas somente com endpoints
  confirmados em fonte oficial (NFSE-08).

### 6.5 XSDs por pasta versionada

- Um diretório por versão: `src/main/resources/xsd/nfse/vX.YY/`.
- **Nunca sobrescrever** o diretório de uma versão anterior (procedimento
  registrado em `nfse-fontes.md` §8).

### 6.6 Um XML dourado por versão

- Golden files (XMLs de referência) mantidos **por versão de leiaute**, sob
  `src/test/resources/golden/`, de modo que a saída de cada adaptador seja
  travada de forma independente.

### 6.7 Nenhuma regra fiscal no controller/serviço principal

- Controller e serviço de aplicação orquestram o fluxo (receber pedido →
  montar DPS → delegar ao adaptador ativo → devolver resultado), **sem** regra
  fiscal, código de serviço, alíquota ou leiaute embutido.
- Toda regra fiscal vive no domínio (com fonte registrada) ou nos adaptadores
  de leiaute.

### 6.8 Nenhum `if` de versão fora do registro de adaptadores

- O único ponto que conhece "qual versão está ativa" é o **registro de
  adaptadores**.
- Nenhum `if (versao.equals("1.02"))` espalhado em controller, serviço ou
  mapeadores; o código recebe o `NfseLayoutPort` ativo por injeção.

### 6.9 Contrato público da API (decisão do Marcus em 2026-12-17)

Este contrato define como um cliente usa a API. Ele é **canônico e estável
entre versões de leiaute**: o cliente não envia tags XML nem número de versão
no payload, e uma troca/rollback de leiaute não exige mudança no cliente.

#### Endpoints

| Método e rota | Uso |
|---|---|
| `POST /api/v1/nfse/xml` | Etapa inicial `XML_ONLY` (NFSE-04): gera e valida o XML da DPS, **sem assinar nem transmitir**. |
| `POST /api/v1/nfse/emissoes` | Etapa posterior, com o **mesmo payload**: assina e transmite. |
| `GET /api/v1/nfse/{chaveAcesso}` | Consulta da NFS-e (NFSE-09). |
| `GET /api/v1/nfse/{chaveAcesso}/eventos/{tipoEvento}/{numSeqEvento}` | Consulta de evento específico (NFSE-09). |
| `POST /api/v1/nfse/{chaveAcesso}/cancelamentos` | Cancelamento (NFSE-10), informando código e motivo. |

Corpo do cancelamento, só isto (autor/ambiente/versão/certificado são
do servidor; campo desconhecido é rejeitado):

```json
{ "codigoMotivo": "1", "motivo": "Erro na emissao em teste de homologacao" }
```

`codigoMotivo`: `1` erro na emissão, `2` serviço não prestado, `9`
outros; `motivo`: 15 a 255 caracteres. Resposta com `status`
(`REGISTRADO`/`REJEITADA`/`FALHA_COMUNICACAO`), `layoutVersion`,
`ambiente`, `chaveAcesso`, `tipoEvento` (`101101`), `eventoXml` e
`erros` oficiais preservados. JSONs e scripts de teste prontos em
`exemplos/nfse-producao-restrita/`.

#### Payload do POST

O POST recebe JSON canônico com os grupos `referenciaExterna`, `tomador`,
`servico`, `valores` e `tributacao`. Exemplo **fictício e ilustrativo**
(códigos e alíquota do exemplo não são regra fiscal):

```json
{
  "referenciaExterna": "pedido-123",
  "tomador": {
    "tipoDocumento": "CNPJ",
    "documento": "00000000000100",
    "nome": "Empresa Exemplo LTDA",
    "email": "financeiro@exemplo.com.br"
  },
  "servico": {
    "codigoTributacaoNacional": "010101",
    "codigoTributacaoMunicipal": "101",
    "descricao": "Desenvolvimento de software",
    "codigoMunicipioPrestacao": "3304557",
    "dataPrestacao": "2026-12-17"
  },
  "valores": {
    "valorServico": 1500.00,
    "descontoIncondicionado": 0.00,
    "valorDeducoes": 0.00
  },
  "tributacao": {
    "iss": { "retido": false, "aliquota": 5.00 },
    "ibsCbs": {
      "cst": "000",
      "cClassTrib": "000001",
      "codigoIndicadorOperacao": "010101",
      "usoConsumoPessoal": false,
      "detalhe": { "codigoCreditoPresumido": "01" }
    }
  }
}
```

Regras do payload:

- Os nomes finais dos campos serão validados contra o XSD oficial na
  NFSE-03/05; este exemplo não substitui a fonte oficial do leiaute.
- Campo desconhecido ou informado e não suportado é **rejeitado
  explicitamente**, nunca descartado em silêncio.
- Valores fiscais são **explícitos**; a API não inventa cálculo tributário.
  Derivação só com regra de fonte oficial registrada.
- **Prestador e certificado A1 não vão no POST.** No MVP, o prestador fica
  configurado no servidor e o certificado em cofre/variável de ambiente do
  operador. Se houver multi-prestador no futuro, o payload enviará apenas um
  `prestadorId` referenciando cadastro interno — nunca certificado ou senha.
- Número/série da DPS são gerados pelo servidor. O cliente envia
  `referenciaExterna` e, na emissão, o header `Idempotency-Key`.
- Opcionais (NFSE-06): `destinatario` no mesmo formato do `tomador`
  (ausente = destinatário igual ao tomador), `tributacao.pisCofins`
  (`cst`, `valorPis`, `valorCofins`; presente só quando informado, P7) e
  o detalhe de IBS/CBS (`detalhe.codigoCreditoPresumido`,
  `detalhe.tributacaoRegular`, `detalhe.diferimento`). Nos CST 400, 410
  e 820, detalhe e `codigoIndicadorOperacao` são rejeitados
  (`ind_gIBSCBS=0`, NT 009 item 2.16); nos demais CST a presença do
  detalhe é explícita, sem presumir a tabela de classificação.

#### Versão do leiaute e ambiente são configuração, não payload

```properties
nfse.layout.version=1.02
nfse.ambiente=PRODUCAO_RESTRITA
nfse.layout.allow-request-override=false
```

- A versão ativa vem de `nfse.layout.version` (`1.02`, com `1.01` como
  rollback). Trocar/rollback é mudar a configuração; o JSON do cliente não
  muda e o adaptador interno correspondente é selecionado no registro.
- O header opcional `X-Nfse-Layout-Version` é apenas válvula de escape para
  teste/rollback: aceita somente valores suportados e somente quando
  `nfse.layout.allow-request-override=true`. Em produção, o override fica
  **desligado por padrão**.
- O ambiente (`PRODUCAO_RESTRITA` / Produção) é **somente por configuração**,
  nunca parâmetro da requisição, para ninguém emitir em produção por engano.
- Toda resposta informa `layoutVersion` e `ambiente` efetivamente usados,
  para auditoria.

---

## 7. Fontes oficiais utilizadas nesta tarefa

| # | Órgão | Título | URL | Data da consulta |
|---|---|---|---|---|
| 1 | CGNFS-e / RFB | Monitoramento das Adesões à NFS-e | https://www.gov.br/nfse/pt-br/municipios/monitoramento-adesoes | 2026-12-11 |
| 2 | CGNFS-e / RFB | Lista de municípios aderentes (`municipios-aderentes-20261124.xlsx`) | https://www.gov.br/nfse/pt-br/municipios/monitoramento-adesoes/municipios-aderentes-20261124.xlsx | 2026-12-11 |
| 3 | CGNFS-e / RFB | Como conveniar-se (processo de adesão municipal) | https://www.gov.br/nfse/pt-br/municipios/como-conveniar-se | 2026-12-11 |
| 4 | CGNFS-e / RFB | Documentação técnica — ambientes (Produção Restrita / Produção) | `docs/fiscal/nfse-fontes.md` §5 | 2026-12-10 |
| 5 | Secretaria Municipal de Fazenda do Rio de Janeiro | Emissão do ISS na Prefeitura do Rio terá mudança a partir de 1º de janeiro de 2026 | https://fazenda.prefeitura.rio/noticias/emissao-do-iss-na-prefeitura-do-rio-tera-mudanca-a-partir-de-1o-de-janeiro-de-2026/ | 2026-12-17 |
| 6 | RFB / CGIBS | Ato Técnico Conjunto nº 15/2026 (09/12/2026, DOU 11/12/2026) — aprova a NT SE/CGNFS-e nº 008 v1.03 (DANFSe) | documentação em gov.br/nfse e cgibs.gov.br; RTC: https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/rtc | registrado em 2026-12-11 |

---

## 8. Pendências que dependem do Marcus (perguntas objetivas)

Estas pendências **não bloqueiam** as fases seguintes que não dependem delas
(NFSE-03 a NFSE-07, que trabalham com a DPS canônica, XML, XSD e assinatura).

| # | Pergunta | Por quê importa | Bloqueia? |
|---|---|---|---|
| P1 | **Qual o perfil do prestador?** (CNPJ — fixo ou multi-prestador?; regime tributário: Simples Nacional / Lucro Presumido / Lucro Real; natureza jurídica) | Define invariantes do agregado de prestador na NFSE-03 e o CNAE/CST aplicáveis. | Não (modela-se de forma genérica; valores concretos entram depois) |
| P2 | **Quais itens da Lista de Serviços (LC 116/2003) serão emitidos no MVP?** (código do serviço/NBS e respectiva descrição) | Necessário para o item de serviço da DPS e para os cenários de golden XML da NFSE-05/06. | Não (estrutura é modelada; itens concretos são dados de teste) |
| P3 | **Qual a alíquota de ISSQN aplicável no Rio de Janeiro** para esses serviços (fonte municipal oficial)? | Necessária para cenários reais de tributação; nunca presumida. | Não (valores são explícitos e fornecidos por configuração/dados de teste) |
| P4 | **Código IBGE do município** do Rio de Janeiro a usar na DPS (a confirmar na tabela oficial **Anexo A — Município IBGE** da documentação). | Campo obrigatório da DPS/NFS-e. | Não (entra como dado; confirmação na tabela oficial antes de produção) |
| P5 | **Quem assina e como o certificado A1 é fornecido?** (cofre/variável de ambiente do operador, fora do repo) | Necessário para a NFSE-07; por regra, segredos ficam fora do repo e fora do alcance da LLM. | Não (NFSE-07 usa certificado de teste autoassinado até lá) |
| P6 | **Endpoint de Produção Restrita da Sefin Nacional** — confirmado na NFSE-08 (fontes §5). | Resolvida; resta o teste real manual com certificado do operador. | Não |
| P7 | **Regra do validador para `tribFed/piscofins` em fato gerador de 2027** ainda não localizada em fonte oficial (checklist NFS-e 2027, 14/12/2026): não se sabe se o grupo some do schema, fica opcional/zerado ou rejeita se preenchido. Não assumir remoção nem zeramento. | A NFSE-06 cobre IBS/CBS, mas ninguém é dono do desligamento do PIS/Cofins — e é a DPS canônica da NFSE-03 que modela esse grupo; se ela nascer assumindo `piscofins` sempre presente, o retrabalho cai na virada para 2027. Decisão de modelagem: NFSE-03 modela o grupo como **opcional** na DPS canônica; NFSE-06 inclui golden com e sem `piscofins` e teste em Produção Restrita registrando o comportamento do validador. | Não (modelagem opcional destrava NFSE-03/NFSE-06; a regra oficial, quando publicada, vira ajuste de adaptador/validação) |

---

## 9. Item de atenção — NT 008 v1.03 / DANFSe

- O **Ato Técnico Conjunto nº 15/2026, de 09/12/2026** (publicado no DOU
  em 11/12/2026, em vigor desde a publicação) aprova a **NT SE/CGNFS-e
  nº 008 v1.03** (nota datada de 02/12/2026), que padroniza as
  especificações do **DANFSe** — documento auxiliar da NFS-e — incluindo os
  campos de IBS e CBS. Documentação técnica oficial (RTC):
  https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/rtc
- A NT 008 v1.03 **não muda a DPS nem o switch de leiaute 1.01 ↔ 1.02**:
  mexe na representação auxiliar, que entra na parte de **consulta** do MVP
  (NFSE-09) e na geração do DANFSe (NFSE-13).
- Ao implementar consulta/DANFSe, usar a **NT 008 v1.03 como referência
  vigente**, não a v1.02.
- Exemplo do risco que motivou a regra de modularidade: versão publicada
  fora do cronograma esperado, com leiaute auxiliar atualizado.

---

## 10. Limites desta tarefa

- Este documento registra **decisões de escopo/ambiente** e a **regra de
  arquitetura de troca de versão**. **Nenhum adaptador, controller, serviço ou
  código de emissão foi implementado aqui.**
- **Nenhuma alteração foi feita em código, testes ou documentação de NF-e.**
- Nenhum certificado, senha, token ou dado real de contribuinte foi incluído.

# Official NFS-e XSD schemas (bundled)

> Este README segue o mesmo padrão do README de origem dos XSDs da NF-e
> (`src/main/resources/xsd/README.md`).

- **Esquema:** NFS-e nacional — Esquemas XSD do leiaute **1.02** (Nota Técnica
  SE/CGNFS-e nº 009).
- **Órgão:** Comitê Gestor da NFS-e (CGNFS-e) / Secretaria-Executiva (SE/NFS-e),
  vinculado à Receita Federal do Brasil.
- **Namespace XML:** `http://www.sped.fazenda.gov.br/nfse`
- **Obtained:** 2026-12-10
- **Source:** Portal Nacional da NFS-e (oficial)
  - https://www.gov.br/nfse/pt-br — Biblioteca → Documentação técnica →
    Documentação Atual (Produção)
  - Pacote: `esquemas-xsd-v1.02-20261208.zip` (publicado em 08/12/2026)
- **Purpose:** fonte autoritativa para validar o XML da DPS/NFS-e gerado
  (futura validação XSD da NFS-e). Estes arquivos **NÃO devem ser modificados**.

## Procedimento reproduzível de obtenção + checksum

O pacote oficial é público e pode ser baixado de:

```
https://www.gov.br/nfse/pt-br/biblioteca/documentacao-tecnica/documentacao-atual/esquemas-xsd-v1.02-20261208.zip
```

| Propriedade | Valor |
|---|---|
| Arquivo | `esquemas-xsd-v1.02-20261208.zip` |
| Tamanho | 40.174 bytes |
| SHA-256 | `1674752917CDA3F7D7BA318C4550E2DD9A1C5AF93009680F24F42616DB4529E3` |
| Conteúdo | pasta `1.02/` com os 10 arquivos listados abaixo |

Os arquivos deste diretório são os mesmos da pasta `1.02/` do pacote, sem
qualquer modificação.

## Files and dependency structure

| File | Role |
|---|---|
| `NFSe_v1.02.xsd` | Entry point — declara o elemento global `NFSe` (`TCNFSe`) |
| `DPS_v1.02.xsd` | Entry point — declara o elemento global `DPS` (`TCDPS`) |
| `evento_v1.02.xsd` | Entry point — elemento global de evento |
| `pedRegEvento_v1.02.xsd` | Entry point — elemento global do pedido de registro de evento |
| `CNC_v1.00.xsd` | Cadastro Nacional de Contribuintes (CNC) |
| `tiposComplexos_v1.02.xsd` | Tipos complexos do leiaute (DPS/NFS-e/eventos) |
| `tiposSimples_v1.02.xsd` | Tipos simples do leiaute |
| `tiposEventos_v1.02.xsd` | Tipos dos eventos |
| `tiposCnc_v1.02.xsd` | Tipos do CNC |
| `xmldsig-core-schema.xsd` | XML signature schema (ICP-Brasil profile) |

Includes/imports (relativos, resolvidos a partir deste diretório):

```
NFSe_v1.02.xsd
  ├── xs:import  → xmldsig-core-schema.xsd (namespace http://www.w3.org/2000/09/xmldsig#)
  └── xs:include → tiposComplexos_v1.02.xsd

DPS_v1.02.xsd
  ├── xs:import  → xmldsig-core-schema.xsd
  └── xs:include → tiposComplexos_v1.02.xsd
```

Os demais entry points (`evento_v1.02.xsd`, `pedRegEvento_v1.02.xsd`,
`CNC_v1.00.xsd`) seguem o mesmo padrão de import/includes relativos.

## Versionamento de leiaute

A regra do repositório é **não sobrescrever** versões anteriores: cada nova
versão do leiaute entra em um subdiretório próprio
(`v1.02/`, `v1.03/`, …), com os XSDs e a documentação correspondente. Veja
`docs/fiscal/nfse-fontes.md` para o inventário completo de fontes, versões e
vigências.

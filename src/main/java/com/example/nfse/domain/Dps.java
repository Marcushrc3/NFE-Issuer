package com.example.nfse.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * DPS canônica da NFS-e (NFSE-03): modelo único, sem XML/XSD/HTTP e sem
 * versão de leiaute. Os adaptadores de leiaute (NFSE-05) convertem este
 * modelo para o XML de cada versão. Valores fiscais são explícitos:
 * nenhum cálculo tributário é derivado aqui.
 *
 * <p>{@code destinatario}, {@code tributacao.ibsCbs} e
 * {@code tributacao.pisCofins} são opcionais: destinatário ausente
 * significa destinatário igual ao tomador; o grupo
 * {@code tribFed/piscofins} é opcional na canônica por decisão
 * registrada na pendência P7 (docs/fiscal/nfse-escopo.md §8), sem
 * presumir remoção nem zeramento em 2027.
 */
public record Dps(
        String referenciaExterna,
        Prestador prestador,
        Tomador tomador,
        Tomador destinatario,
        Servico servico,
        Valores valores,
        Tributacao tributacao) {

    public Dps {
        referenciaExterna = texto(referenciaExterna, "referenciaExterna");
        Objects.requireNonNull(prestador, "prestador");
        Objects.requireNonNull(tomador, "tomador");
        Objects.requireNonNull(servico, "servico");
        Objects.requireNonNull(valores, "valores");
        Objects.requireNonNull(tributacao, "tributacao");
    }

    /** Prestador configurado no servidor; nunca vem do payload público. */
    public record Prestador(String cnpj, String nome, String inscricaoMunicipal, String codigoMunicipio) {
        public Prestador {
            cnpj = digitos(cnpj, "prestador.cnpj", 14);
            nome = texto(nome, "prestador.nome");
            inscricaoMunicipal = inscricaoMunicipal == null || inscricaoMunicipal.isBlank()
                    ? null : inscricaoMunicipal.trim();
            codigoMunicipio = digitos(codigoMunicipio, "prestador.codigoMunicipio", 7);
        }
    }

    public enum TipoDocumento { CPF, CNPJ }

    public record Tomador(TipoDocumento tipoDocumento, String documento, String nome, String email) {
        public Tomador {
            Objects.requireNonNull(tipoDocumento, "tomador.tipoDocumento");
            documento = digitos(documento, "tomador.documento", tipoDocumento == TipoDocumento.CPF ? 11 : 14);
            nome = texto(nome, "tomador.nome");
            if (email != null && !email.isBlank() && !email.contains("@")) {
                throw new IllegalArgumentException("tomador.email inválido");
            }
            email = email == null || email.isBlank() ? null : email.trim();
        }
    }

    public record Servico(
            String codigoTributacaoNacional,
            String codigoTributacaoMunicipal,
            String descricao,
            String codigoMunicipioPrestacao,
            LocalDate dataPrestacao) {

        public Servico {
            codigoTributacaoNacional = digitos(codigoTributacaoNacional, "servico.codigoTributacaoNacional", 6);
            codigoTributacaoMunicipal = codigoTributacaoMunicipal == null || codigoTributacaoMunicipal.isBlank()
                    ? null : digitos(codigoTributacaoMunicipal, "servico.codigoTributacaoMunicipal", 3);
            descricao = texto(descricao, "servico.descricao");
            codigoMunicipioPrestacao = digitos(codigoMunicipioPrestacao, "servico.codigoMunicipioPrestacao", 7);
            Objects.requireNonNull(dataPrestacao, "servico.dataPrestacao");
        }
    }

    public record Valores(BigDecimal valorServico, BigDecimal descontoIncondicionado, BigDecimal valorDeducoes) {
        public Valores {
            valorServico = dinheiro(valorServico, "valores.valorServico");
            if (valorServico.signum() <= 0) {
                throw new IllegalArgumentException("valores.valorServico deve ser positivo");
            }
            descontoIncondicionado = descontoIncondicionado == null
                    ? BigDecimal.ZERO : dinheiro(descontoIncondicionado, "valores.descontoIncondicionado");
            valorDeducoes = valorDeducoes == null
                    ? BigDecimal.ZERO : dinheiro(valorDeducoes, "valores.valorDeducoes");
            if (descontoIncondicionado.add(valorDeducoes).compareTo(valorServico) > 0) {
                throw new IllegalArgumentException("desconto + deduções não pode superar o valor do serviço");
            }
        }
    }

    public record Tributacao(Iss iss, IbsCbs ibsCbs, PisCofins pisCofins) {
        public Tributacao {
            Objects.requireNonNull(iss, "tributacao.iss");
        }

        public record Iss(boolean retido, BigDecimal aliquota) {
            public Iss {
                aliquota = dinheiro(aliquota, "tributacao.iss.aliquota");
                if (aliquota.compareTo(BigDecimal.valueOf(100)) > 0) {
                    throw new IllegalArgumentException("tributacao.iss.aliquota acima de 100");
                }
            }
        }

        /**
         * IBS/CBS explícito (NFSE-06, NT 009 item 2.16): CST/cClassTrib
         * ficam fora do grupo detalhado ({@code gIBSCBS} no leiaute), cuja
         * presença segue o indicador oficial {@code ind_gIBSCBS} da tabela
         * de classificação. Nos CST 400 (isenção), 410 (imunidade/não
         * incidência) e 820 (tributação em documento específico) o
         * indicador é 0: detalhe e código indicador da operação não são
         * informados. Para os demais CST o indicador depende do
         * cClassTrib, então a presença do detalhe é explícita do cliente
         * e nenhuma obrigatoriedade é presumida aqui.
         */
        public record IbsCbs(String cst, String cClassTrib, String codigoIndicadorOperacao,
                             Boolean usoConsumoPessoal, Detalhe detalhe) {

            public IbsCbs(String cst, String cClassTrib) {
                this(cst, cClassTrib, null, null, null);
            }

            public IbsCbs {
                cst = digitos(cst, "tributacao.ibsCbs.cst", 3);
                cClassTrib = digitos(cClassTrib, "tributacao.ibsCbs.cClassTrib", 6);
                codigoIndicadorOperacao = codigoIndicadorOperacao == null
                        || codigoIndicadorOperacao.isBlank() ? null
                        : digitos(codigoIndicadorOperacao,
                                "tributacao.ibsCbs.codigoIndicadorOperacao", 6);
                if ((cst.equals("400") || cst.equals("410") || cst.equals("820"))
                        && (detalhe != null || codigoIndicadorOperacao != null)) {
                    throw new IllegalArgumentException("tributacao.ibsCbs: CST " + cst
                            + " não informa grupo detalhado nem codigoIndicadorOperacao"
                            + " (ind_gIBSCBS=0, NT 009 item 2.16)");
                }
            }

            /** Grupo detalhado opcional; presença explícita, sem cálculo derivado. */
            public record Detalhe(String codigoCreditoPresumido,
                                  TributacaoRegular tributacaoRegular,
                                  Diferimento diferimento) {
                public Detalhe {
                    codigoCreditoPresumido = codigoCreditoPresumido == null
                            || codigoCreditoPresumido.isBlank() ? null
                            : digitos(codigoCreditoPresumido,
                                    "tributacao.ibsCbs.detalhe.codigoCreditoPresumido", 2);
                }

                public record TributacaoRegular(String cst, String cClassTrib) {
                    public TributacaoRegular {
                        cst = digitos(cst, "tributacao.ibsCbs.detalhe.tributacaoRegular.cst", 3);
                        cClassTrib = digitos(cClassTrib,
                                "tributacao.ibsCbs.detalhe.tributacaoRegular.cClassTrib", 6);
                    }
                }

                public record Diferimento(BigDecimal percentualUf, BigDecimal percentualMunicipio,
                                          BigDecimal percentualCbs) {
                    public Diferimento {
                        percentualUf = percentual(percentualUf,
                                "tributacao.ibsCbs.detalhe.diferimento.percentualUf");
                        percentualMunicipio = percentual(percentualMunicipio,
                                "tributacao.ibsCbs.detalhe.diferimento.percentualMunicipio");
                        percentualCbs = percentual(percentualCbs,
                                "tributacao.ibsCbs.detalhe.diferimento.percentualCbs");
                    }
                }
            }
        }

        /** Grupo opcional (P7): presente só quando informado; CST exigido pelo leiaute. */
        public record PisCofins(String cst, BigDecimal valorPis, BigDecimal valorCofins) {
            public PisCofins {
                cst = digitos(cst, "tributacao.pisCofins.cst", 2);
                valorPis = dinheiro(valorPis, "tributacao.pisCofins.valorPis");
                valorCofins = dinheiro(valorCofins, "tributacao.pisCofins.valorCofins");
            }
        }
    }

    private static String texto(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " é obrigatório");
        }
        return valor.trim();
    }

    private static String digitos(String valor, String campo, int tamanho) {
        String limpo = texto(valor, campo).replaceAll("\\D", "");
        if (limpo.length() != tamanho) {
            throw new IllegalArgumentException(campo + " deve ter " + tamanho + " dígitos");
        }
        return limpo;
    }

    private static BigDecimal percentual(BigDecimal valor, String campo) {
        valor = dinheiro(valor, campo);
        if (valor.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException(campo + " acima de 100");
        }
        return valor;
    }

    private static BigDecimal dinheiro(BigDecimal valor, String campo) {
        Objects.requireNonNull(valor, campo);
        if (valor.signum() < 0 || valor.scale() > 2) {
            throw new IllegalArgumentException(campo + " deve ser >= 0 com até 2 casas decimais");
        }
        return valor;
    }
}

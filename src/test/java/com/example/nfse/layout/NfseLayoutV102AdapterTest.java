package com.example.nfse.layout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.nfse.domain.Dps;
import com.example.nfse.domain.Dps.Prestador;
import com.example.nfse.domain.Dps.Servico;
import com.example.nfse.domain.Dps.TipoDocumento;
import com.example.nfse.domain.Dps.Tomador;
import com.example.nfse.domain.Dps.Tributacao;
import com.example.nfse.domain.Dps.Valores;
import com.example.nfse.layout.NfseLayoutPort.Parametros;
import com.example.nfse.layout.NfseLayoutPort.XmlInvalidoException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

/** Dados fictícios, conforme AGENTS.md. */
class NfseLayoutV102AdapterTest {

    private final NfseLayoutV102Adapter adapter = new NfseLayoutV102Adapter();

    private static Dps dps(Tributacao tributacao) {
        return dps(tributacao, null);
    }

    private static Dps dps(Tributacao tributacao, Tomador destinatario) {
        return new Dps(
                "pedido-123",
                new Prestador("00000000000100", "Prestador Exemplo LTDA", null, "3304557"),
                new Tomador(TipoDocumento.CNPJ, "00000000000200", "Empresa Exemplo LTDA",
                        "financeiro@exemplo.com.br"),
                destinatario,
                new Servico("010101", "101", "Desenvolvimento de software", "3304557",
                        LocalDate.of(2026, 12, 17)),
                new Valores(new BigDecimal("1500.00"), null, null),
                tributacao);
    }

    private static Parametros parametros() {
        return new Parametros(false, OffsetDateTime.parse("2026-12-17T10:00:00-03:00"),
                "1", 1, "NFE-Issuer 0.1", 1, 0, 1);
    }

    @Test
    void geraXmlValidoIgualAoGolden() throws Exception {
        Dps dps = dps(new Tributacao(
                new Tributacao.Iss(false, new BigDecimal("5.00")),
                new Tributacao.IbsCbs("000", "000001"),
                null));
        String xml = adapter.gerarXml(dps, parametros());
        String golden = new String(getClass().getResourceAsStream("/golden/nfse/dps-v1.02.xml")
                .readAllBytes(), StandardCharsets.UTF_8);
        assertThat(semEspacos(xml)).isEqualTo(semEspacos(golden));
        assertThat(adapter.versao()).isEqualTo("1.02");
    }

    @Test
    void geraGoldenComDetalheIbsCbsDestinatarioEPisCofins() throws Exception {
        var detalhe = new Tributacao.IbsCbs.Detalhe("01",
                new Tributacao.IbsCbs.Detalhe.TributacaoRegular("000", "000001"),
                new Tributacao.IbsCbs.Detalhe.Diferimento(
                        new BigDecimal("10.00"), new BigDecimal("10.00"), new BigDecimal("10.00")));
        Dps dps = dps(new Tributacao(
                new Tributacao.Iss(false, new BigDecimal("5.00")),
                new Tributacao.IbsCbs("000", "000001", "010101", false, detalhe),
                new Tributacao.PisCofins("01", new BigDecimal("9.75"), new BigDecimal("45.00"))),
                new Tomador(TipoDocumento.CNPJ, "00000000000300", "Destinatario Exemplo LTDA",
                        "destinatario@exemplo.com.br"));
        String xml = adapter.gerarXml(dps, parametros());
        String golden = new String(getClass()
                .getResourceAsStream("/golden/nfse/dps-v1.02-ibscbs-detalhe.xml")
                .readAllBytes(), StandardCharsets.UTF_8);
        assertThat(semEspacos(xml)).isEqualTo(semEspacos(golden));
    }

    @Test
    void cst400410820SemGrupoDetalhadoNemCIndOp() {
        for (String cst : new String[] {"400", "410", "820"}) {
            Dps dps = dps(new Tributacao(
                    new Tributacao.Iss(false, new BigDecimal("5.00")),
                    new Tributacao.IbsCbs(cst, cst + "001"),
                    null));
            String xml = adapter.gerarXml(dps, parametros());
            assertThat(xml).contains("<CST>" + cst + "</CST>")
                    .doesNotContain("<gIBSCBS>", "<cIndOp>");
        }
    }

    @Test
    void incluiPisCofinsSomenteQuandoInformado() {
        Dps dps = dps(new Tributacao(
                new Tributacao.Iss(true, new BigDecimal("2.00")),
                null,
                new Tributacao.PisCofins("01", new BigDecimal("9.75"), new BigDecimal("45.00"))));
        String xml = adapter.gerarXml(dps, parametros());
        assertThat(xml).contains("<tribFed><piscofins><CST>01</CST><vPis>9.75</vPis>")
                .doesNotContain("<IBSCBS>");
    }

    @Test
    void rejeitaXmlForaDoXsdEDoctype() {
        assertThatThrownBy(() -> adapter.validar("<DPS xmlns=\"http://www.sped.fazenda.gov.br/nfse\"/>"))
                .isInstanceOf(XmlInvalidoException.class);
        assertThatThrownBy(() -> adapter.validar(
                "<?xml version=\"1.0\"?><!DOCTYPE DPS [<!ENTITY x \"y\">]><DPS>&x;</DPS>"))
                .isInstanceOf(XmlInvalidoException.class);
    }

    private static String semEspacos(String xml) {
        return xml.replaceAll(">\\s+<", "><").trim();
    }
}

package com.example.nfse.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.nfse.domain.Dps.Prestador;
import com.example.nfse.domain.Dps.Servico;
import com.example.nfse.domain.Dps.TipoDocumento;
import com.example.nfse.domain.Dps.Tomador;
import com.example.nfse.domain.Dps.Tributacao;
import com.example.nfse.domain.Dps.Valores;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** Dados fictícios, conforme AGENTS.md. */
class DpsTest {

    private static Dps dpsValida() {
        return new Dps(
                "pedido-123",
                new Prestador("00.000.000/0001-00", "Prestador Exemplo LTDA", null, "3304557"),
                new Tomador(TipoDocumento.CNPJ, "00000000000100", "Empresa Exemplo LTDA", "financeiro@exemplo.com.br"),
                null,
                new Servico("010101", "101", "Desenvolvimento de software", "3304557", LocalDate.of(2026, 12, 17)),
                new Valores(new BigDecimal("1500.00"), null, null),
                new Tributacao(
                        new Tributacao.Iss(false, new BigDecimal("5.00")),
                        new Tributacao.IbsCbs("000", "000001"),
                        null));
    }

    @Test
    void montaDpsValidaENormalizaDocumentos() {
        Dps dps = dpsValida();
        assertThat(dps.prestador().cnpj()).isEqualTo("00000000000100");
        assertThat(dps.valores().descontoIncondicionado()).isEqualTo(BigDecimal.ZERO);
        assertThat(dps.tributacao().pisCofins()).isNull(); // P7: grupo opcional
    }

    @Test
    void aceitaPisCofinsQuandoInformado() {
        Tributacao tributacao = new Tributacao(
                new Tributacao.Iss(true, new BigDecimal("2.00")),
                null,
                new Tributacao.PisCofins("01", new BigDecimal("9.75"), new BigDecimal("45.00")));
        assertThat(tributacao.pisCofins().valorCofins()).isEqualByComparingTo("45.00");
    }

    @Test
    void rejeitaDetalheECIndOpNosCst400410820() {
        var detalhe = new Tributacao.IbsCbs.Detalhe("01", null, null);
        for (String cst : new String[] {"400", "410", "820"}) {
            assertThatThrownBy(() -> new Tributacao.IbsCbs(cst, cst + "001", null, null, detalhe))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("ind_gIBSCBS=0");
            assertThatThrownBy(() -> new Tributacao.IbsCbs(cst, cst + "001", "010101", null, null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void rejeitaDocumentoComTamanhoErrado() {
        assertThatThrownBy(() -> new Tomador(TipoDocumento.CPF, "123", "Fulano", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("tomador.documento");
    }

    @Test
    void rejeitaValorServicoNaoPositivoEDescontoMaiorQueServico() {
        assertThatThrownBy(() -> new Valores(BigDecimal.ZERO, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Valores(
                        new BigDecimal("100.00"), new BigDecimal("80.00"), new BigDecimal("30.00")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejeitaCodigoMunicipioInvalidoEAliquotaAcimaDeCem() {
        assertThatThrownBy(() -> new Servico("010101", null, "Serviço", "330455", LocalDate.now()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Tributacao.Iss(false, new BigDecimal("100.01")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejeitaCamposObrigatoriosAusentes() {
        assertThatThrownBy(() -> new Dps(" ", dpsValida().prestador(), dpsValida().tomador(),
                        null, dpsValida().servico(), dpsValida().valores(), dpsValida().tributacao()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Tributacao(null, null, null))
                .isInstanceOf(NullPointerException.class);
    }
}

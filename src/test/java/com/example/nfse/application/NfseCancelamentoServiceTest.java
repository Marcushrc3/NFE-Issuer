package com.example.nfse.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.nfe.infrastructure.signature.SelfSignedTestCertificate;
import com.example.nfse.signature.NfseDpsSigner;
import com.example.nfse.transmission.NfseSefinClient;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;

/**
 * NFSE-10 com dados fictícios, certificado TEST-ONLY já versionado e mock
 * local da Sefin: nenhuma transmissão real.
 */
class NfseCancelamentoServiceTest {

    private static final String CHAVE = "33045570000000000100000000000000000000000000000001";
    private static final String MOTIVO = "Erro na emissao em teste de homologacao";

    @Test
    void xmlDoPedidoBateComGoldenEValidaNoXsd() throws Exception {
        String xml = NfseCancelamentoService.gerarXml(CHAVE, "00000000000100", "1", MOTIVO,
                "NFE-Issuer 0.1",
                OffsetDateTime.of(2026, 12, 19, 20, 0, 0, 0, ZoneOffset.ofHours(-3)));
        String golden = new String(getClass()
                .getResourceAsStream("/golden/nfse/ped-reg-evento-cancelamento-v1.02.xml")
                .readAllBytes(), StandardCharsets.UTF_8).trim();
        assertThat(xml).isEqualTo(golden);
    }

    @Test
    void cancelaAssinandoValidandoERegistrandoNoMock() throws Exception {
        AtomicReference<String> corpo = new AtomicReference<>();
        String resposta = "{\"tipoAmbiente\":2,\"eventoXmlGZipB64\":\""
                + gzipBase64("<evento><infEvento/></evento>") + "\"}";
        NfseSefinClient cliente = new NfseSefinClient(
                URI.create("https://sefin.producaorestrita.nfse.gov.br/SefinNacional"),
                requisicao -> {
                    corpo.set(requisicao.corpoJson());
                    return new NfseSefinClient.RespostaHttp(201, resposta);
                });
        NfseDpsSigner signer = NfseDpsSigner.carregar(
                Path.of(SelfSignedTestCertificate.KEYSTORE_FILE),
                SelfSignedTestCertificate.KEYSTORE_PASSWORD.toCharArray(),
                NfseDpsSigner.Algoritmo.SHA1);
        var service = new NfseCancelamentoService(
                Optional.of(cliente), Optional.of(signer), propriedades());
        var resultado = service.cancelar(CHAVE, "1", MOTIVO);
        assertThat(resultado.status()).isEqualTo("REGISTRADO");
        assertThat(resultado.tipoEvento()).isEqualTo("101101");
        assertThat(resultado.eventoXml()).contains("<evento>");
        assertThat(corpo.get()).contains("pedidoRegistroEventoXmlGZipB64");
    }

    @Test
    void rejeitaCodigoMotivoEChaveForaDoLeiaute() {
        assertThatThrownBy(() -> NfseCancelamentoService.gerarXml(
                CHAVE, "00000000000100", "3", MOTIVO, "app", OffsetDateTime.now()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("codigoMotivo");
        assertThatThrownBy(() -> NfseCancelamentoService.gerarXml(
                CHAVE, "00000000000100", "1", "curto", "app", OffsetDateTime.now()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("15 a 255");
        assertThatThrownBy(() -> NfseCancelamentoService.gerarXml(
                "123", "00000000000100", "1", MOTIVO, "app", OffsetDateTime.now()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("chaveAcesso");
    }

    @Test
    void semTransmissaoHabilitadaErroControlado() {
        var service = new NfseCancelamentoService(
                Optional.empty(), Optional.empty(), propriedades());
        assertThatThrownBy(() -> service.cancelar(CHAVE, "1", MOTIVO))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Cancelamento desligado");
    }

    private static NfseXmlService.Properties propriedades() {
        return new NfseXmlService.Properties(
                NfseXmlService.Ambiente.PRODUCAO_RESTRITA,
                new NfseXmlService.Properties.Layout("1.02", false),
                new NfseXmlService.Properties.Prestador(
                        "00000000000100", "Prestador Exemplo LTDA", null, "3304557"),
                new NfseXmlService.Properties.Emissao("1", 1, "NFE-Issuer 0.1", 1, 0, 1),
                new NfseXmlService.Properties.Assinatura(
                        "", "", NfseDpsSigner.Algoritmo.SHA1),
                new NfseXmlService.Properties.Transmissao(true, "", 30));
    }

    private static String gzipBase64(String xml) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
            gzip.write(xml.getBytes(StandardCharsets.UTF_8));
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }
}

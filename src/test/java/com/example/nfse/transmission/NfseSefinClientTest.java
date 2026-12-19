package com.example.nfse.transmission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;

/** Mock local da Sefin Nacional com respostas gravadas (NFSE-08), sem rede. */
class NfseSefinClientTest {

    private final AtomicReference<String> corpoRecebido = new AtomicReference<>();
    private final AtomicReference<URI> uriRecebida = new AtomicReference<>();

    private NfseSefinClient cliente(int httpStatus, String resposta) {
        return new NfseSefinClient(URI.create("https://sefin.producaorestrita.nfse.gov.br/SefinNacional"),
                (uri, corpo) -> {
                    uriRecebida.set(uri);
                    corpoRecebido.set(corpo);
                    return new NfseSefinClient.RespostaHttp(httpStatus, resposta);
                });
    }

    @Test
    void autorizada201DecodificaXmlEEnviaDpsGzipBase64() throws Exception {
        var resultado = cliente(201,
                "{\"tipoAmbiente\":2,\"idDps\":\"DPS123\",\"chaveAcesso\":\"3304557abc\","
                        + "\"nfseXmlGZipB64\":\"" + gzipBase64("<NFSe><infNFSe/></NFSe>") + "\","
                        + "\"alertas\":[]}")
                .transmitir("<DPS><infDPS Id=\"DPS123\"/></DPS>");
        assertEquals(NfseSefinClient.Status.AUTORIZADA, resultado.status());
        assertEquals("3304557abc", resultado.chaveAcesso());
        assertEquals("DPS123", resultado.idDps());
        assertTrue(resultado.nfseXml().contains("<NFSe>"));
        assertEquals("https://sefin.producaorestrita.nfse.gov.br/SefinNacional/nfse",
                uriRecebida.get().toString());
        String enviado = corpoRecebido.get();
        assertTrue(enviado.contains("\"dpsXmlGZipB64\""));
        String b64 = enviado.replaceAll(".*\"dpsXmlGZipB64\"\\s*:\\s*\"([^\"]+)\".*", "$1");
        try (GZIPInputStream gzip = new GZIPInputStream(
                new ByteArrayInputStream(Base64.getDecoder().decode(b64)))) {
            assertTrue(new String(gzip.readAllBytes(), StandardCharsets.UTF_8).contains("infDPS"));
        }
    }

    @Test
    void rejeitada400PreservaCodigoEDescricaoOficiais() {
        var resultado = cliente(400,
                "{\"erros\":[{\"codigo\":\"E0006\",\"descricao\":\"tpAmb divergente\","
                        + "\"complemento\":\"infDPS/tpAmb\"}]}")
                .transmitir("<DPS/>");
        assertEquals(NfseSefinClient.Status.REJEITADA, resultado.status());
        assertEquals("E0006", resultado.erros().get(0).codigo());
        assertEquals("tpAmb divergente", resultado.erros().get(0).descricao());
    }

    @Test
    void resposta202EhEmProcessamentoSemFabricarAutorizacao() {
        var resultado = cliente(202, "{\"idDps\":\"DPS123\"}").transmitir("<DPS/>");
        assertEquals(NfseSefinClient.Status.EM_PROCESSAMENTO, resultado.status());
        assertNull(resultado.chaveAcesso());
    }

    @Test
    void erro500EhFalhaDeComunicacaoComEstadoIncerto() {
        var resultado = cliente(500, "{}").transmitir("<DPS/>");
        assertEquals(NfseSefinClient.Status.FALHA_COMUNICACAO, resultado.status());
    }

    private static String gzipBase64(String xml) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
            gzip.write(xml.getBytes(StandardCharsets.UTF_8));
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }
}

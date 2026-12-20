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

    private static final String CHAVE = "33045570000000000100000000000000000000000000000001";
    private final AtomicReference<String> corpoRecebido = new AtomicReference<>();
    private final AtomicReference<URI> uriRecebida = new AtomicReference<>();
    private final AtomicReference<String> metodoRecebido = new AtomicReference<>();

    private NfseSefinClient cliente(int httpStatus, String resposta) {
        return new NfseSefinClient(URI.create("https://sefin.producaorestrita.nfse.gov.br/SefinNacional"),
                requisicao -> {
                    metodoRecebido.set(requisicao.metodo());
                    uriRecebida.set(requisicao.uri());
                    corpoRecebido.set(requisicao.corpoJson());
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

    @Test
    void consultaNfse200DecodificaXmlComGet() throws Exception {
        var resultado = cliente(200,
                "{\"chaveAcesso\":\"" + CHAVE + "\",\"idDps\":\"DPS123\","
                        + "\"nfseXmlGZipB64\":\"" + gzipBase64("<NFSe><infNFSe/></NFSe>") + "\"}")
                .consultarNfse(CHAVE);
        assertEquals(NfseSefinClient.StatusConsulta.ENCONTRADA, resultado.status());
        assertTrue(resultado.nfseXml().contains("<NFSe>"));
        assertEquals("GET", metodoRecebido.get());
        assertEquals("https://sefin.producaorestrita.nfse.gov.br/SefinNacional/nfse/" + CHAVE,
                uriRecebida.get().toString());
    }

    @Test
    void consulta404EhNaoEncontradaNaoFalhaDeComunicacao() {
        var resultado = cliente(404, "{\"erros\":[{\"codigo\":\"E0000\","
                + "\"descricao\":\"NFS-e não localizada\"}]}").consultarNfse(CHAVE);
        assertEquals(NfseSefinClient.StatusConsulta.NAO_ENCONTRADA, resultado.status());
        assertEquals("E0000", resultado.erros().get(0).codigo());
    }

    @Test
    void consulta403EhSemPermissaoE500EhFalhaDeComunicacao() {
        assertEquals(NfseSefinClient.StatusConsulta.SEM_PERMISSAO,
                cliente(403, "{}").consultarNfse(CHAVE).status());
        assertEquals(NfseSefinClient.StatusConsulta.FALHA_COMUNICACAO,
                cliente(500, "{}").consultarNfse(CHAVE).status());
    }

    @Test
    void consultaEventoEspecificoDecodificaArquivoXmlDuploBase64() throws Exception {
        String duplo = Base64.getEncoder().encodeToString(
                gzipBase64("<evento><infEvento/></evento>").getBytes(StandardCharsets.UTF_8));
        var resultado = cliente(200,
                "{\"eventos\":[{\"chaveAcesso\":\"" + CHAVE + "\",\"tipoEvento\":\"101101\","
                        + "\"numeroPedidoRegistroEvento\":\"1\","
                        + "\"dataHoraRecebimento\":\"2026-12-19T20:00:00-03:00\","
                        + "\"arquivoXml\":\"" + duplo + "\"}]}")
                .consultarEvento(CHAVE, "101101", 1);
        assertEquals(NfseSefinClient.StatusConsulta.ENCONTRADA, resultado.status());
        assertEquals(1, resultado.eventos().size());
        assertTrue(resultado.eventos().get(0).eventoXml().contains("<evento>"));
        assertEquals("https://sefin.producaorestrita.nfse.gov.br/SefinNacional/nfse/" + CHAVE
                + "/eventos/101101/1", uriRecebida.get().toString());
    }

    @Test
    void consultaEvento404EhNaoEncontrada() {
        var resultado = cliente(404, "{}").consultarEvento(CHAVE, "101101", 1);
        assertEquals(NfseSefinClient.StatusConsulta.NAO_ENCONTRADA, resultado.status());
        assertTrue(resultado.eventos().isEmpty());
    }

    @Test
    void registroEvento201DecodificaXmlEEnviaPedidoGzipBase64() throws Exception {
        var resultado = cliente(201,
                "{\"tipoAmbiente\":2,\"eventoXmlGZipB64\":\""
                        + gzipBase64("<evento><infEvento/></evento>") + "\",\"alertas\":[]}")
                .registrarEvento(CHAVE, "<pedRegEvento><infPedReg Id=\"PRE123\"/></pedRegEvento>");
        assertEquals(NfseSefinClient.StatusEvento.REGISTRADO, resultado.status());
        assertTrue(resultado.eventoXml().contains("<evento>"));
        assertEquals("POST", metodoRecebido.get());
        assertEquals("https://sefin.producaorestrita.nfse.gov.br/SefinNacional/nfse/" + CHAVE
                + "/eventos", uriRecebida.get().toString());
        String enviado = corpoRecebido.get();
        assertTrue(enviado.contains("\"pedidoRegistroEventoXmlGZipB64\""));
        String b64 = enviado.replaceAll(
                ".*\"pedidoRegistroEventoXmlGZipB64\"\\s*:\\s*\"([^\"]+)\".*", "$1");
        try (GZIPInputStream gzip = new GZIPInputStream(
                new ByteArrayInputStream(Base64.getDecoder().decode(b64)))) {
            assertTrue(new String(gzip.readAllBytes(), StandardCharsets.UTF_8)
                    .contains("infPedReg"));
        }
    }

    @Test
    void registroEvento400EhRejeitadoPreservandoErroOficial() {
        var resultado = cliente(400,
                "{\"erros\":[{\"codigo\":\"E0001\","
                        + "\"descricao\":\"NFS-e ja cancelada\"}]}")
                .registrarEvento(CHAVE, "<pedRegEvento/>");
        assertEquals(NfseSefinClient.StatusEvento.REJEITADO, resultado.status());
        assertEquals("E0001", resultado.erros().get(0).codigo());
        assertNull(resultado.eventoXml());
    }

    @Test
    void registroEvento500Ou201SemXmlEhFalhaSemFabricarAceite() {
        assertEquals(NfseSefinClient.StatusEvento.FALHA_COMUNICACAO,
                cliente(500, "{}").registrarEvento(CHAVE, "<pedRegEvento/>").status());
        assertEquals(NfseSefinClient.StatusEvento.FALHA_COMUNICACAO,
                cliente(201, "{}").registrarEvento(CHAVE, "<pedRegEvento/>").status());
    }

    private static String gzipBase64(String xml) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
            gzip.write(xml.getBytes(StandardCharsets.UTF_8));
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }
}

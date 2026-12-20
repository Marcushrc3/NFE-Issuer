package com.example.nfse.transmission;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

/**
 * Emissão, consulta e registro de evento na Sefin Nacional (NFSE-08/09/10).
 *
 * <p>Contrato registrado em {@code docs/fiscal/nfse-fontes.md}: a página
 * oficial "APIs - Prod. Restrita e Produção" publica a Sefin Nacional de
 * Produção Restrita; emissão é {@code POST {base}/nfse}, consulta da NFS-e
 * é {@code GET {base}/nfse/{chaveAcesso}} e consulta de evento específico
 * é {@code GET {base}/nfse/{chaveAcesso}/eventos/{tipoEvento}/{numSeqEvento}},
 * sobre mTLS com o mesmo A1 da assinatura. Nunca fabrica autorização nem
 * documento: sem XML legível na resposta, o status não é sucesso.
 *
 * <p>TLS sempre com validação padrão da JVM (trust manager default), sem
 * bypass. URL base e timeout vêm de configuração; produção não é default
 * de nada aqui.
 */
public class NfseSefinClient {

    private final URI baseUrl;
    private final Transporte transporte;

    public NfseSefinClient(URI baseUrl, Transporte transporte) {
        this.baseUrl = Objects.requireNonNull(baseUrl, "transmissao.baseUrl");
        this.transporte = Objects.requireNonNull(transporte, "transmissao.transporte");
    }

    /** Costura de transporte para testes com mock/fixtures, sem rede. */
    @FunctionalInterface
    public interface Transporte {
        RespostaHttp enviar(Requisicao requisicao) throws IOException, InterruptedException;
    }

    public record Requisicao(String metodo, URI uri, String corpoJson) {
    }

    public record RespostaHttp(int status, String corpo) {
    }

    /** Cliente mTLS com o A1 (PKCS#12) configurado no servidor. */
    public static NfseSefinClient criar(URI baseUrl, Path certificadoPkcs12, char[] senha,
                                        Duration timeout) {
        if (!"https".equalsIgnoreCase(baseUrl.getScheme())) {
            throw new TransmissaoException("nfse.transmissao.base-url deve ser https: " + baseUrl);
        }
        try (InputStream entrada = Files.newInputStream(certificadoPkcs12)) {
            KeyStore keyStore = KeyStore.getInstance("PKCS12");
            keyStore.load(entrada, senha);
            KeyManagerFactory keyManagers = KeyManagerFactory.getInstance(
                    KeyManagerFactory.getDefaultAlgorithm());
            keyManagers.init(keyStore, senha);
            TrustManagerFactory trustManagers = TrustManagerFactory.getInstance(
                    TrustManagerFactory.getDefaultAlgorithm());
            trustManagers.init((KeyStore) null); // cadeia padrão da JVM, sem bypass
            SSLContext ssl = SSLContext.getInstance("TLS");
            ssl.init(keyManagers.getKeyManagers(), trustManagers.getTrustManagers(), null);
            HttpClient http = HttpClient.newBuilder()
                    .sslContext(ssl)
                    .version(HttpClient.Version.HTTP_1_1)
                    .connectTimeout(timeout)
                    .build();
            return new NfseSefinClient(baseUrl, requisicao -> {
                HttpRequest.Builder builder = HttpRequest.newBuilder(requisicao.uri())
                        .timeout(timeout)
                        .header("Accept", "application/json");
                if ("POST".equals(requisicao.metodo())) {
                    builder.header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(
                                    requisicao.corpoJson(), StandardCharsets.UTF_8));
                } else {
                    builder.GET();
                }
                HttpRequest request = builder.build();
                HttpResponse<String> response = http.send(request,
                        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                return new RespostaHttp(response.statusCode(),
                        response.body() == null ? "" : response.body());
            });
        } catch (TransmissaoException e) {
            throw e;
        } catch (Exception e) {
            throw new TransmissaoException(
                    "Não foi possível configurar mTLS da transmissão com o certificado "
                            + "configurado (ambiente/cofre): " + e.getClass().getSimpleName(), e);
        }
    }

    /** Envia a DPS já assinada e mapeia o resultado sem inventar estado. */
    public Resultado transmitir(String xmlDpsAssinado) {
        String corpo = "{\"dpsXmlGZipB64\":\"" + gzipBase64(xmlDpsAssinado) + "\"}";
        try {
            RespostaHttp response = transporte.enviar(new Requisicao("POST",
                    URI.create(semBarraFinal(baseUrl) + "/nfse"), corpo));
            return mapear(response.status(), response.corpo() == null ? "" : response.corpo());
        } catch (IOException e) {
            // Timeout/IO: estado incerto, nunca reemitir às cegas (NFSE-12).
            return new Resultado(Status.FALHA_COMUNICACAO, 0, null, null, null,
                    List.of(new Mensagem("COMUNICACAO",
                            "Falha de comunicação com a Sefin Nacional: "
                                    + e.getClass().getSimpleName(), null)),
                    List.of());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TransmissaoException("Transmissão interrompida", e);
        }
    }

    /** Consulta a NFS-e pela chave de acesso oficial de 50 posições. */
    public Consulta consultarNfse(String chaveAcesso) {
        validarChave(chaveAcesso);
        try {
            RespostaHttp response = transporte.enviar(new Requisicao("GET",
                    URI.create(semBarraFinal(baseUrl) + "/nfse/" + chaveAcesso), null));
            return mapearConsulta(chaveAcesso, response.status(),
                    response.corpo() == null ? "" : response.corpo());
        } catch (IOException e) {
            return falhaConsulta(chaveAcesso, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TransmissaoException("Consulta interrompida", e);
        }
    }

    /**
     * Consulta um evento específico. O manual lista também a coleção
     * {@code /eventos}, mas a Produção Restrita observada responde 405 sem
     * tipo/sequencial; por isso só o caminho específico é exposto aqui.
     */
    public ConsultaEvento consultarEvento(String chaveAcesso, String tipoEvento, int numSeqEvento) {
        validarChave(chaveAcesso);
        if (tipoEvento == null || !tipoEvento.matches("\\d{6}")) {
            throw new IllegalArgumentException("tipoEvento deve ter 6 dígitos");
        }
        if (numSeqEvento < 1) {
            throw new IllegalArgumentException("numSeqEvento deve ser positivo");
        }
        try {
            RespostaHttp response = transporte.enviar(new Requisicao("GET",
                    URI.create(semBarraFinal(baseUrl) + "/nfse/" + chaveAcesso
                            + "/eventos/" + tipoEvento + "/" + numSeqEvento), null));
            return mapearConsultaEvento(chaveAcesso, response.status(),
                    response.corpo() == null ? "" : response.corpo());
        } catch (IOException e) {
            return new ConsultaEvento(StatusConsulta.FALHA_COMUNICACAO, 0, chaveAcesso, List.of(),
                    List.of(new Mensagem("COMUNICACAO",
                            "Falha de comunicação com a Sefin Nacional: "
                                    + e.getClass().getSimpleName(), null)), List.of());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TransmissaoException("Consulta de evento interrompida", e);
        }
    }

    /**
     * Registra o pedido de evento já assinado (NFSE-10, ex.: cancelamento
     * 101101): {@code POST {base}/nfse/{chaveAcesso}/eventos} com JSON
     * {@code pedidoRegistroEventoXmlGZipB64}, conforme o Manual dos
     * Contribuintes das APIs do Emissor Público Nacional. Aceite só com
     * 201 e XML do evento legível; nunca fabrica registro.
     */
    public RegistroEvento registrarEvento(String chaveAcesso, String xmlPedRegEventoAssinado) {
        validarChave(chaveAcesso);
        String corpo = "{\"pedidoRegistroEventoXmlGZipB64\":\""
                + gzipBase64(xmlPedRegEventoAssinado) + "\"}";
        try {
            RespostaHttp response = transporte.enviar(new Requisicao("POST",
                    URI.create(semBarraFinal(baseUrl) + "/nfse/" + chaveAcesso + "/eventos"), corpo));
            return mapearRegistroEvento(chaveAcesso, response.status(),
                    response.corpo() == null ? "" : response.corpo());
        } catch (IOException e) {
            // Timeout/IO: estado incerto; consultar o evento antes de repetir.
            return new RegistroEvento(StatusEvento.FALHA_COMUNICACAO, 0, chaveAcesso, null,
                    List.of(new Mensagem("COMUNICACAO",
                            "Falha de comunicação com a Sefin Nacional: "
                                    + e.getClass().getSimpleName(), null)), List.of());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TransmissaoException("Registro de evento interrompido", e);
        }
    }

    static RegistroEvento mapearRegistroEvento(String chaveSolicitada, int httpStatus, String json) {
        String eventoXml = decodificarEvento(primeiro(json, "eventoXmlGZipB64", "arquivoXml"));
        List<Mensagem> erros = mensagens(json, "erros");
        if (erros.isEmpty()) {
            erros = mensagens(json, "erro");
        }
        List<Mensagem> alertas = mensagens(json, "alertas");
        StatusEvento status;
        if (httpStatus == 201 && eventoXml != null) {
            status = StatusEvento.REGISTRADO;
        } else if (httpStatus == 400 || httpStatus == 401 || httpStatus == 403
                || httpStatus == 404 || httpStatus == 422) {
            status = StatusEvento.REJEITADO;
            if (erros.isEmpty()) {
                erros = List.of(new Mensagem("HTTP_" + httpStatus,
                        "Sefin Nacional rejeitou o pedido de evento sem detalhe estruturado", null));
            }
        } else {
            status = StatusEvento.FALHA_COMUNICACAO;
            if (erros.isEmpty()) {
                erros = List.of(new Mensagem("HTTP_" + httpStatus,
                        "Resposta inesperada da Sefin Nacional; estado do evento incerto, "
                                + "consultar antes de repetir", null));
            }
        }
        return new RegistroEvento(status, httpStatus, chaveSolicitada, eventoXml, erros, alertas);
    }

    static Consulta mapearConsulta(String chaveSolicitada, int httpStatus, String json) {
        String chave = campo(json, "chaveAcesso");
        String nfseXml = decodificar(campo(json, "nfseXmlGZipB64"));
        List<Mensagem> erros = mensagens(json, "erros");
        List<Mensagem> alertas = mensagens(json, "alertas");
        StatusConsulta status;
        if (httpStatus == 200 && nfseXml != null) {
            status = StatusConsulta.ENCONTRADA;
        } else if (httpStatus == 404) {
            status = StatusConsulta.NAO_ENCONTRADA;
            if (erros.isEmpty()) {
                erros = List.of(new Mensagem("HTTP_404", "NFS-e não encontrada na Sefin Nacional", null));
            }
        } else if (httpStatus == 401 || httpStatus == 403) {
            status = StatusConsulta.SEM_PERMISSAO;
            if (erros.isEmpty()) {
                erros = List.of(new Mensagem("HTTP_" + httpStatus,
                        "Certificado sem permissão para consultar esta NFS-e", null));
            }
        } else {
            status = StatusConsulta.FALHA_COMUNICACAO;
            if (erros.isEmpty()) {
                erros = List.of(new Mensagem("HTTP_" + httpStatus,
                        "Resposta inesperada da Sefin Nacional na consulta", null));
            }
        }
        return new Consulta(status, httpStatus, chave == null ? chaveSolicitada : chave,
                campo(json, "idDps"), nfseXml, erros, alertas);
    }

    static ConsultaEvento mapearConsultaEvento(String chaveSolicitada, int httpStatus, String json) {
        List<Evento> eventos = eventos(json);
        List<Mensagem> erros = mensagens(json, "erros");
        List<Mensagem> alertas = mensagens(json, "alertas");
        StatusConsulta status;
        if (httpStatus == 200 && !eventos.isEmpty()) {
            status = StatusConsulta.ENCONTRADA;
        } else if (httpStatus == 404 || (httpStatus == 200 && eventos.isEmpty())) {
            status = StatusConsulta.NAO_ENCONTRADA;
            if (erros.isEmpty()) {
                erros = List.of(new Mensagem("HTTP_" + httpStatus,
                        "Evento não encontrado na Sefin Nacional", null));
            }
        } else if (httpStatus == 401 || httpStatus == 403) {
            status = StatusConsulta.SEM_PERMISSAO;
            if (erros.isEmpty()) {
                erros = List.of(new Mensagem("HTTP_" + httpStatus,
                        "Certificado sem permissão para consultar este evento", null));
            }
        } else {
            status = StatusConsulta.FALHA_COMUNICACAO;
            if (erros.isEmpty()) {
                erros = List.of(new Mensagem("HTTP_" + httpStatus,
                        "Resposta inesperada da Sefin Nacional na consulta de evento", null));
            }
        }
        return new ConsultaEvento(status, httpStatus, chaveSolicitada, eventos, erros, alertas);
    }

    private Consulta falhaConsulta(String chaveAcesso, IOException e) {
        return new Consulta(StatusConsulta.FALHA_COMUNICACAO, 0, chaveAcesso, null, null,
                List.of(new Mensagem("COMUNICACAO",
                        "Falha de comunicação com a Sefin Nacional: "
                                + e.getClass().getSimpleName(), null)), List.of());
    }

    private static void validarChave(String chaveAcesso) {
        if (chaveAcesso == null || !chaveAcesso.matches("[A-Za-z0-9]{50}")) {
            throw new IllegalArgumentException("chaveAcesso deve ter 50 posições alfanuméricas");
        }
    }

    private static List<Evento> eventos(String json) {
        List<Evento> resultado = new ArrayList<>();
        Matcher array = Pattern.compile("\"eventos\"\\s*:\\s*\\[(.*?)]", Pattern.DOTALL).matcher(json);
        if (array.find()) {
            Matcher objetos = Pattern.compile("\\{(.*?)}", Pattern.DOTALL).matcher(array.group(1));
            while (objetos.find()) {
                String objeto = objetos.group(1);
                String xml = decodificarEvento(primeiro(objeto, "arquivoXml", "eventoXmlGZipB64"));
                if (xml != null) {
                    resultado.add(new Evento(campo(objeto, "chaveAcesso"),
                            campo(objeto, "tipoEvento"),
                            campo(objeto, "numeroPedidoRegistroEvento"),
                            campo(objeto, "dataHoraRecebimento"), xml));
                }
            }
        }
        if (resultado.isEmpty()) {
            String xml = decodificarEvento(campo(json, "eventoXmlGZipB64"));
            if (xml != null) {
                resultado.add(new Evento(campo(json, "chaveAcesso"), campo(json, "tipoEvento"),
                        campo(json, "numeroPedidoRegistroEvento"),
                        campo(json, "dataHoraRecebimento"), xml));
            }
        }
        return List.copyOf(resultado);
    }

    /** Aceita gzip+b64 e o duplo base64 observado em {@code arquivoXml}. */
    private static String decodificarEvento(String valor) {
        String xml = decodificar(valor);
        if (xml != null) {
            return xml;
        }
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            String interno = new String(Base64.getDecoder().decode(valor), StandardCharsets.UTF_8).trim();
            xml = decodificar(interno);
            return xml != null ? xml : (interno.startsWith("<") ? interno : null);
        } catch (Exception e) {
            return null;
        }
    }


    static Resultado mapear(int httpStatus, String json) {
        String chave = campo(json, "chaveAcesso");
        String idDps = campo(json, "idDps");
        String nfseXml = decodificar(campo(json, "nfseXmlGZipB64"));
        List<Mensagem> erros = mensagens(json, "erros");
        List<Mensagem> alertas = mensagens(json, "alertas");
        Status status;
        if (httpStatus == 201 && chave != null && nfseXml != null) {
            status = Status.AUTORIZADA;
        } else if (httpStatus == 202) {
            status = Status.EM_PROCESSAMENTO;
        } else if (httpStatus == 400 || httpStatus == 403 || httpStatus == 422) {
            status = Status.REJEITADA;
            if (erros.isEmpty()) {
                erros = List.of(new Mensagem("HTTP_" + httpStatus,
                        "Sefin Nacional rejeitou a DPS sem detalhe estruturado", null));
            }
        } else {
            status = Status.FALHA_COMUNICACAO;
            if (erros.isEmpty()) {
                erros = List.of(new Mensagem("HTTP_" + httpStatus,
                        "Resposta inesperada da Sefin Nacional; estado da DPS incerto", null));
            }
        }
        return new Resultado(status, httpStatus, chave, idDps, nfseXml, erros, alertas);
    }

    private static String semBarraFinal(URI base) {
        String texto = base.toString();
        return texto.endsWith("/") ? texto.substring(0, texto.length() - 1) : texto;
    }

    private static String gzipBase64(String xml) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
                gzip.write(xml.getBytes(StandardCharsets.UTF_8));
            }
            return Base64.getEncoder().encodeToString(bytes.toByteArray());
        } catch (IOException e) {
            throw new TransmissaoException("Falha ao compactar o XML assinado", e);
        }
    }

    private static String decodificar(String gzipBase64) {
        if (gzipBase64 == null || gzipBase64.isBlank()) {
            return null;
        }
        try (GZIPInputStream gzip = new GZIPInputStream(
                new ByteArrayInputStream(Base64.getDecoder().decode(gzipBase64)))) {
            return new String(gzip.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null; // sem XML legível não há autorização fabricada
        }
    }

    private static String campo(String json, String nome) {
        Matcher matcher = Pattern.compile(
                "\"" + Pattern.quote(nome) + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
                .matcher(json);
        return matcher.find() ? desescapar(matcher.group(1)) : null;
    }

    private static List<Mensagem> mensagens(String json, String nome) {
        List<Mensagem> resultado = new ArrayList<>();
        Matcher array = Pattern.compile(
                "\"" + Pattern.quote(nome) + "\"\\s*:\\s*\\[(.*?)]", Pattern.DOTALL).matcher(json);
        if (!array.find()) {
            return resultado;
        }
        Matcher objetos = Pattern.compile("\\{(.*?)}", Pattern.DOTALL).matcher(array.group(1));
        while (objetos.find()) {
            String objeto = objetos.group(1);
            String codigo = primeiro(objeto, "codigo", "Codigo", "code");
            String descricao = primeiro(objeto, "descricao", "Descricao", "mensagem", "message");
            String complemento = primeiro(objeto, "complemento", "Complemento", "campo");
            if (codigo != null || descricao != null) {
                resultado.add(new Mensagem(codigo, descricao, complemento));
            }
        }
        if (resultado.isEmpty()) {
            Matcher textos = Pattern.compile("\"((?:\\\\.|[^\"\\\\])*)\"").matcher(array.group(1));
            while (textos.find()) {
                resultado.add(new Mensagem(null, desescapar(textos.group(1)), null));
            }
        }
        return List.copyOf(resultado);
    }

    private static String primeiro(String json, String... nomes) {
        for (String nome : nomes) {
            String valor = campo(json, nome);
            if (valor != null) {
                return valor;
            }
        }
        return null;
    }

    private static String desescapar(String texto) {
        return texto.replace("\\\"", "\"").replace("\\\\", "\\")
                .replace("\\/", "/").replace("\\n", "\n").replace("\\r", "\r")
                .replace("\\t", "\t");
    }

    public enum Status { AUTORIZADA, REJEITADA, EM_PROCESSAMENTO, FALHA_COMUNICACAO }

    /** Código/descrição oficiais preservados, sem tradução inventada. */
    public record Mensagem(String codigo, String descricao, String complemento) {
    }

    public record Resultado(Status status, int httpStatus, String chaveAcesso, String idDps,
                            String nfseXml, List<Mensagem> erros, List<Mensagem> alertas) {
    }

    public enum StatusConsulta { ENCONTRADA, NAO_ENCONTRADA, SEM_PERMISSAO, FALHA_COMUNICACAO }

    public record Consulta(StatusConsulta status, int httpStatus, String chaveAcesso, String idDps,
                           String nfseXml, List<Mensagem> erros, List<Mensagem> alertas) {
    }

    public record Evento(String chaveAcesso, String tipoEvento, String numeroPedidoRegistroEvento,
                         String dataHoraRecebimento, String eventoXml) {
    }

    public record ConsultaEvento(StatusConsulta status, int httpStatus, String chaveAcesso,
                                 List<Evento> eventos, List<Mensagem> erros,
                                 List<Mensagem> alertas) {
    }

    public enum StatusEvento { REGISTRADO, REJEITADO, FALHA_COMUNICACAO }

    public record RegistroEvento(StatusEvento status, int httpStatus, String chaveAcesso,
                                 String eventoXml, List<Mensagem> erros,
                                 List<Mensagem> alertas) {
    }

    public static class TransmissaoException extends IllegalStateException {
        public TransmissaoException(String mensagem) {
            super(mensagem);
        }

        public TransmissaoException(String mensagem, Throwable causa) {
            super(mensagem, causa);
        }
    }
}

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
 * Transmissão da DPS assinada para a Sefin Nacional (NFSE-08).
 *
 * <p>Contrato registrado em {@code docs/fiscal/nfse-fontes.md}: a página
 * oficial "APIs - Prod. Restrita e Produção" publica a Sefin Nacional de
 * Produção Restrita; a emissão é {@code POST {base}/nfse}, JSON com
 * {@code dpsXmlGZipB64} (XML assinado em UTF-8, GZip, Base64), sobre mTLS
 * com o mesmo A1 da assinatura. Sucesso síncrono é 201 com
 * {@code chaveAcesso}, {@code idDps} e {@code nfseXmlGZipB64}; rejeição
 * preserva código/descrição oficiais de {@code erros}/{@code alertas}.
 * Nunca fabrica autorização: sem 201 + chave/XML, o status não é
 * {@link Status#AUTORIZADA}.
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
        RespostaHttp enviar(URI uri, String corpoJson) throws IOException, InterruptedException;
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
            return new NfseSefinClient(baseUrl, (uri, corpo) -> {
                HttpRequest request = HttpRequest.newBuilder(uri)
                        .timeout(timeout)
                        .header("Content-Type", "application/json")
                        .header("Accept", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(corpo, StandardCharsets.UTF_8))
                        .build();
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
            RespostaHttp response = transporte.enviar(
                    URI.create(semBarraFinal(baseUrl) + "/nfse"), corpo);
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
            throw new TransmissaoException("Falha ao compactar a DPS assinada", e);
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

    public static class TransmissaoException extends IllegalStateException {
        public TransmissaoException(String mensagem) {
            super(mensagem);
        }

        public TransmissaoException(String mensagem, Throwable causa) {
            super(mensagem, causa);
        }
    }
}

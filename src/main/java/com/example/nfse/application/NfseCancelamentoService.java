package com.example.nfse.application;

import com.example.nfse.signature.NfseDpsSigner;
import com.example.nfse.transmission.NfseSefinClient;
import java.io.StringReader;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.SchemaFactory;

/**
 * Cancelamento de NFS-e (NFSE-10): monta o pedido de registro de evento
 * 101101 no leiaute 1.02, valida contra o XSD oficial
 * {@code pedRegEvento_v1.02.xsd}, assina o {@code infPedReg} com o A1 do
 * servidor, valida o assinado e registra na Sefin Nacional.
 *
 * <p>Regras só do XSD/manual registrados em
 * {@code docs/fiscal/nfse-fontes.md}: {@code cMotivo} 1 (erro na emissão),
 * 2 (serviço não prestado) ou 9 (outros); {@code xMotivo} de 15 a 255
 * caracteres; {@code Id = "PRE" + chaveAcesso + "101101"}. Prazo de
 * cancelamento não é presumido aqui: quem rejeita fora do prazo é a
 * Sefin/município, com código oficial preservado no resultado.
 *
 * <p>Opt-in pela mesma configuração da transmissão e restrito à
 * Produção Restrita nesta etapa. Autor, ambiente, versão e certificado
 * são do servidor; o cliente informa só chave, código e motivo.
 */
public class NfseCancelamentoService {

    public static final String TIPO_EVENTO_CANCELAMENTO = "101101";
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final String XSD_EVENTO = "/xsd/nfse/v1.02/pedRegEvento_v1.02.xsd";

    private final Optional<NfseSefinClient> cliente;
    private final Optional<NfseDpsSigner> assinador;
    private final NfseXmlService.Properties properties;

    public NfseCancelamentoService(Optional<NfseSefinClient> cliente,
                                   Optional<NfseDpsSigner> assinador,
                                   NfseXmlService.Properties properties) {
        this.cliente = Objects.requireNonNull(cliente);
        this.assinador = Objects.requireNonNull(assinador);
        this.properties = Objects.requireNonNull(properties);
    }

    public Resultado cancelar(String chaveAcesso, String codigoMotivo, String motivo) {
        NfseSefinClient sefin = cliente.orElseThrow(() -> new IllegalStateException(
                "Cancelamento desligado: defina nfse.transmissao.enabled=true e o certificado "
                        + "A1 no servidor (ambiente/cofre) para cancelar em Produção Restrita"));
        if (properties.ambiente() != NfseXmlService.Ambiente.PRODUCAO_RESTRITA) {
            throw new IllegalStateException(
                    "NFSE-10 cancela apenas em PRODUCAO_RESTRITA; produção não habilitada");
        }
        if (!"1.02".equals(properties.layout().version())) {
            throw new IllegalStateException("Cancelamento implementado só no leiaute 1.02; "
                    + "nfse.layout.version=" + properties.layout().version());
        }
        NfseDpsSigner signer = assinador.orElseThrow(() -> new NfseDpsSigner.AssinaturaException(
                "Assinatura não configurada: defina nfse.assinatura.certificado-path e "
                        + "nfse.assinatura.certificado-senha (ambiente/cofre) para assinar o evento"));
        String xml = gerarXml(chaveAcesso, properties.prestador().cnpj(), codigoMotivo, motivo,
                properties.emissao().verAplic(), OffsetDateTime.now(FUSO));
        validarXsd(xml);
        String assinado = signer.assinarPedidoEvento(xml);
        validarXsd(assinado);
        var registro = sefin.registrarEvento(chaveAcesso, assinado);
        return new Resultado(registro.status().name(), properties.layout().version(),
                properties.ambiente().name(), registro.chaveAcesso(),
                TIPO_EVENTO_CANCELAMENTO, registro.eventoXml(), registro.httpStatus(),
                registro.erros(), registro.alertas());
    }

    /**
     * XML do pedido de cancelamento (sem assinatura), determinístico para
     * golden/teste. Autor é o prestador configurado no servidor (CNPJ).
     */
    static String gerarXml(String chaveAcesso, String cnpjAutor, String codigoMotivo,
                           String motivo, String verAplic, OffsetDateTime dhEvento) {
        if (chaveAcesso == null
                || !chaveAcesso.matches("[0-9]{9}[0-9A-Z]{14}[0-9]{22}[0-9A-Z]{4}[0-9]")) {
            throw new IllegalArgumentException(
                    "chaveAcesso deve seguir o padrão oficial de 50 posições do leiaute 1.02");
        }
        if (cnpjAutor == null || !cnpjAutor.matches("\\d{14}")) {
            throw new IllegalArgumentException(
                    "Prestador configurado sem CNPJ de 14 dígitos para ser o autor do evento");
        }
        if (!List.of("1", "2", "9").contains(codigoMotivo)) {
            throw new IllegalArgumentException(
                    "codigoMotivo deve ser 1 (erro na emissão), 2 (serviço não prestado) ou 9 (outros)");
        }
        String xMotivo = motivo == null ? "" : motivo.trim();
        if (xMotivo.length() < 15 || xMotivo.length() > 255) {
            throw new IllegalArgumentException("motivo deve ter de 15 a 255 caracteres");
        }
        String dh = dhEvento.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX"));
        return "<pedRegEvento xmlns=\"http://www.sped.fazenda.gov.br/nfse\" versao=\"1.02\">"
                + "<infPedReg Id=\"PRE" + chaveAcesso + TIPO_EVENTO_CANCELAMENTO + "\">"
                + "<tpAmb>2</tpAmb>"
                + "<verAplic>" + escapar(verAplic) + "</verAplic>"
                + "<dhEvento>" + dh + "</dhEvento>"
                + "<CNPJAutor>" + cnpjAutor + "</CNPJAutor>"
                + "<chNFSe>" + chaveAcesso + "</chNFSe>"
                + "<e101101><xDesc>Cancelamento de NFS-e</xDesc>"
                + "<cMotivo>" + codigoMotivo + "</cMotivo>"
                + "<xMotivo>" + escapar(xMotivo) + "</xMotivo></e101101>"
                + "</infPedReg></pedRegEvento>";
    }

    private static String escapar(String texto) {
        return texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private static void validarXsd(String xml) {
        try {
            var factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "file");
            var schema = factory.newSchema(
                    NfseCancelamentoService.class.getResource(XSD_EVENTO));
            schema.newValidator().validate(new StreamSource(new StringReader(xml)));
        } catch (Exception e) {
            throw new IllegalArgumentException(
                    "Pedido de cancelamento fora do XSD oficial v1.02: " + e.getMessage(), e);
        }
    }

    public record Resultado(String status, String layoutVersion, String ambiente,
                            String chaveAcesso, String tipoEvento, String eventoXml,
                            int httpStatusSefin, List<NfseSefinClient.Mensagem> erros,
                            List<NfseSefinClient.Mensagem> alertas) {
    }
}

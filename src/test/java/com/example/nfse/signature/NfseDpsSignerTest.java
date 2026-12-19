package com.example.nfse.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.nfse.application.NfseXmlService;
import com.example.nfse.domain.Dps;
import com.example.nfe.infrastructure.signature.SelfSignedTestCertificate;
import com.example.nfse.layout.NfseLayoutV102Adapter;
import com.example.nfse.signature.NfseDpsSigner.Algoritmo;
import com.example.nfse.signature.NfseDpsSigner.AssinaturaException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import javax.xml.XMLConstants;
import javax.xml.crypto.dsig.XMLSignature;
import javax.xml.crypto.dsig.XMLSignatureFactory;
import javax.xml.crypto.dsig.dom.DOMValidateContext;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/**
 * NFSE-07 com o certificado autoassinado TEST-ONLY já versionado no
 * repo ({@code src/test/resources/testcert/nfe-test.p12}) e dados
 * fictícios, conforme AGENTS.md. Nenhum certificado real entra no repo.
 */
class NfseDpsSignerTest {

    private static final Path CERTIFICADO_TESTE =
            Path.of(SelfSignedTestCertificate.KEYSTORE_FILE);
    private static final char[] SENHA_TESTE =
            SelfSignedTestCertificate.KEYSTORE_PASSWORD.toCharArray();
    private static final String XMDSIG = "http://www.w3.org/2000/09/xmldsig#";

    private final NfseLayoutV102Adapter adapter = new NfseLayoutV102Adapter();

    private String xmlGolden() throws Exception {
        return new String(getClass().getResourceAsStream("/golden/nfse/dps-v1.02.xml")
                .readAllBytes(), StandardCharsets.UTF_8);
    }

    @Test
    void assinaDpsComPadraoDoManualEValidaContraXsdCompleto() throws Exception {
        NfseDpsSigner signer = NfseDpsSigner.carregar(CERTIFICADO_TESTE, SENHA_TESTE, Algoritmo.SHA1);
        String assinado = signer.assinar(xmlGolden());

        // XSD completo da versão (inclui ds:Signature) aceita o assinado.
        adapter.validar(assinado);

        Document documento = parse(assinado);
        Element infDps = (Element) documento.getElementsByTagNameNS(
                "http://www.sped.fazenda.gov.br/nfse", "infDPS").item(0);
        NodeList signatures = documento.getElementsByTagNameNS(XMDSIG, "Signature");
        assertThat(signatures.getLength()).isEqualTo(1);
        Element signature = (Element) signatures.item(0);
        // Irmão de infDPS dentro de DPS, sem prefixo ds: (padrão NFS-e).
        assertThat(signature.getParentNode()).isEqualTo(infDps.getParentNode());
        assertThat(signature.getPrefix()).isNull();
        assertThat(assinado).contains("<Signature xmlns=\"" + XMDSIG + "\">");

        Element reference = (Element) documento.getElementsByTagNameNS(XMDSIG, "Reference").item(0);
        assertThat(reference.getAttribute("URI")).isEqualTo("#" + infDps.getAttribute("Id"));
        assertThat(algoritmos(documento, "SignatureMethod"))
                .containsExactly("http://www.w3.org/2000/09/xmldsig#rsa-sha1");
        assertThat(algoritmos(documento, "DigestMethod"))
                .containsExactly("http://www.w3.org/2000/09/xmldsig#sha1");
        assertThat(algoritmos(documento, "CanonicalizationMethod"))
                .containsExactly("http://www.w3.org/TR/2001/REC-xml-c14n-20010315");
        assertThat(algoritmos(documento, "Transform")).containsExactly(
                "http://www.w3.org/2000/09/xmldsig#enveloped-signature",
                "http://www.w3.org/TR/2001/REC-xml-c14n-20010315");
        // EndCertOnly: um único X509Certificate no KeyInfo.
        assertThat(documento.getElementsByTagNameNS(XMDSIG, "X509Certificate").getLength())
                .isEqualTo(1);

        assertThat(assinaturaValida(documento)).isTrue();
    }

    @Test
    void algoritmoSha256EhOpcaoExplicita() throws Exception {
        NfseDpsSigner signer = NfseDpsSigner.carregar(CERTIFICADO_TESTE, SENHA_TESTE, Algoritmo.SHA256);
        String assinado = signer.assinar(xmlGolden());
        adapter.validar(assinado);
        Document documento = parse(assinado);
        assertThat(algoritmos(documento, "SignatureMethod"))
                .containsExactly("http://www.w3.org/2001/04/xmldsig-more#rsa-sha256");
        assertThat(algoritmos(documento, "DigestMethod"))
                .containsExactly("http://www.w3.org/2001/04/xmlenc#sha256");
        assertThat(assinaturaValida(documento)).isTrue();
    }

    @Test
    void senhaErradaEhErroControladoSemSegredo() {
        assertThatThrownBy(() -> NfseDpsSigner.carregar(
                CERTIFICADO_TESTE, "errada".toCharArray(), Algoritmo.SHA1))
                .isInstanceOf(AssinaturaException.class)
                .hasMessageContaining("nfse.assinatura.certificado-path")
                .hasMessageNotContaining("errada");
    }

    @Test
    void semConfiguracaoDeAssinaturaErroControladoExplicito() {
        NfseXmlService service = new NfseXmlService(propriedades(), List.of(adapter), Optional.empty());
        assertThatThrownBy(() -> service.gerarXmlAssinado("pedido-123", tomador(), null, servico(),
                valores(), tributacao(), null))
                .isInstanceOf(AssinaturaException.class)
                .hasMessageContaining("Assinatura não configurada");
    }

    @Test
    void serviceGeraAssinaEValida() {
        NfseDpsSigner signer = NfseDpsSigner.carregar(CERTIFICADO_TESTE, SENHA_TESTE, Algoritmo.SHA1);
        NfseXmlService service = new NfseXmlService(propriedades(), List.of(adapter), Optional.of(signer));
        var resultado = service.gerarXmlAssinado("pedido-123", tomador(), null, servico(),
                valores(), tributacao(), null);
        assertThat(resultado.layoutVersion()).isEqualTo("1.02");
        assertThat(resultado.xml()).contains("<Signature xmlns=\"" + XMDSIG + "\">");
        adapter.validar(resultado.xml());
    }

    private static NfseXmlService.Properties propriedades() {
        return new NfseXmlService.Properties(
                NfseXmlService.Ambiente.PRODUCAO_RESTRITA,
                new NfseXmlService.Properties.Layout("1.02", false),
                new NfseXmlService.Properties.Prestador(
                        "00000000000100", "Prestador Exemplo LTDA", null, "3304557"),
                new NfseXmlService.Properties.Emissao("1", 1, "NFE-Issuer 0.1", 1, 0, 1),
                new NfseXmlService.Properties.Assinatura("", "", Algoritmo.SHA1),
                new NfseXmlService.Properties.Transmissao(false, "", 30));
    }

    private static Dps.Tomador tomador() {
        return new Dps.Tomador(Dps.TipoDocumento.CNPJ, "00000000000200",
                "Empresa Exemplo LTDA", "financeiro@exemplo.com.br");
    }

    private static Dps.Servico servico() {
        return new Dps.Servico("010101", "101", "Desenvolvimento de software", "3304557",
                LocalDate.of(2026, 12, 17));
    }

    private static Dps.Valores valores() {
        return new Dps.Valores(new BigDecimal("1500.00"), null, null);
    }

    private static Dps.Tributacao tributacao() {
        return new Dps.Tributacao(new Dps.Tributacao.Iss(false, new BigDecimal("5.00")),
                new Dps.Tributacao.IbsCbs("000", "000001"), null);
    }

    private static List<String> algoritmos(Document documento, String elemento) {
        NodeList nodes = documento.getElementsByTagNameNS(XMDSIG, elemento);
        return java.util.stream.IntStream.range(0, nodes.getLength())
                .mapToObj(i -> ((Element) nodes.item(i)).getAttribute("Algorithm"))
                .toList();
    }

    private static boolean assinaturaValida(Document documento) throws Exception {
        Element infDps = (Element) documento.getElementsByTagNameNS(
                "http://www.sped.fazenda.gov.br/nfse", "infDPS").item(0);
        infDps.setIdAttribute("Id", true);
        Element signature = (Element) documento.getElementsByTagNameNS(XMDSIG, "Signature").item(0);
        var keySelector = new javax.xml.crypto.KeySelector() {
            @Override
            public javax.xml.crypto.KeySelectorResult select(
                    javax.xml.crypto.dsig.keyinfo.KeyInfo keyInfo,
                    javax.xml.crypto.KeySelector.Purpose purpose,
                    javax.xml.crypto.AlgorithmMethod method,
                    javax.xml.crypto.XMLCryptoContext context) {
                var x509 = (javax.xml.crypto.dsig.keyinfo.X509Data) keyInfo.getContent().get(0);
                var certificado = (java.security.cert.X509Certificate) x509.getContent().get(0);
                return () -> certificado.getPublicKey();
            }
        };
        DOMValidateContext contexto = new DOMValidateContext(keySelector, signature);
        contexto.setProperty("org.jcp.xml.dsig.secureValidation", Boolean.FALSE);
        XMLSignature xmlSignature = XMLSignatureFactory.getInstance("DOM")
                .unmarshalXMLSignature(contexto);
        return xmlSignature.validate(contexto);
    }

    private static Document parse(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        return factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
    }
}

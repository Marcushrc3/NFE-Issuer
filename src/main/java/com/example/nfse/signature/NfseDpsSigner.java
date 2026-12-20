package com.example.nfse.signature;

import java.io.InputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.Enumeration;
import java.util.List;
import java.util.Objects;
import javax.xml.XMLConstants;
import javax.xml.crypto.dsig.CanonicalizationMethod;
import javax.xml.crypto.dsig.DigestMethod;
import javax.xml.crypto.dsig.Reference;
import javax.xml.crypto.dsig.SignatureMethod;
import javax.xml.crypto.dsig.SignedInfo;
import javax.xml.crypto.dsig.Transform;
import javax.xml.crypto.dsig.XMLSignature;
import javax.xml.crypto.dsig.XMLSignatureFactory;
import javax.xml.crypto.dsig.dom.DOMSignContext;
import javax.xml.crypto.dsig.keyinfo.KeyInfo;
import javax.xml.crypto.dsig.keyinfo.KeyInfoFactory;
import javax.xml.crypto.dsig.keyinfo.X509Data;
import javax.xml.crypto.dsig.spec.C14NMethodParameterSpec;
import javax.xml.crypto.dsig.spec.TransformParameterSpec;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

/**
 * Assinatura XMLDSig da DPS (NFSE-07), separada do domínio e do adaptador
 * de leiaute: recebe o XML já gerado/validado e devolve o XML assinado.
 *
 * <p>Parâmetros do padrão de assinatura da NFS-e nacional (fontes em
 * {@code docs/fiscal/nfse-fontes.md}): assinatura envelopada, {@code
 * Signature} como irmão de {@code infDPS} dentro de {@code DPS}, {@code
 * Reference URI} apontando para o {@code Id} do {@code infDPS},
 * transformações enveloped-signature + C14N 1.0, canonicalização C14N 1.0
 * e {@code KeyInfo} com apenas o certificado do assinante (EndCertOnly).
 * O algoritmo padrão do manual é RSA-SHA1/SHA-1; RSA-SHA256/SHA-256 é
 * aceito por integrações em produção, então fica como opção explícita de
 * configuração ({@code nfse.assinatura.algoritmo}), a confirmar em
 * Produção Restrita na NFSE-08 — nunca presumido em silêncio.
 *
 * <p>Credenciais só via ambiente/cofre: o certificado A1 (PKCS#12) e a
 * senha vêm de configuração do servidor, nunca do payload nem do repo.
 * Parsing endurecido (DOCTYPE/XXE rejeitados), como no adaptador.
 */
public class NfseDpsSigner {

    private static final String NFSE_NAMESPACE = "http://www.sped.fazenda.gov.br/nfse";

    private final PrivateKey chavePrivada;
    private final X509Certificate certificado;
    private final Algoritmo algoritmo;

    public NfseDpsSigner(PrivateKey chavePrivada, X509Certificate certificado, Algoritmo algoritmo) {
        this.chavePrivada = Objects.requireNonNull(chavePrivada, "assinatura.chavePrivada");
        this.certificado = Objects.requireNonNull(certificado, "assinatura.certificado");
        this.algoritmo = Objects.requireNonNull(algoritmo, "assinatura.algoritmo");
    }

    /**
     * Carrega o A1 (PKCS#12) do caminho configurado. Erro controlado e sem
     * segredo na mensagem quando o arquivo/senha não conferem.
     */
    public static NfseDpsSigner carregar(Path certificadoPkcs12, char[] senha, Algoritmo algoritmo) {
        try (InputStream entrada = Files.newInputStream(certificadoPkcs12)) {
            KeyStore keyStore = KeyStore.getInstance("PKCS12");
            keyStore.load(entrada, senha);
            Enumeration<String> aliases = keyStore.aliases();
            while (aliases.hasMoreElements()) {
                String alias = aliases.nextElement();
                if (keyStore.isKeyEntry(alias)) {
                    PrivateKey chave = (PrivateKey) keyStore.getKey(alias, senha);
                    X509Certificate certificado = (X509Certificate) keyStore.getCertificate(alias);
                    if (chave != null && certificado != null) {
                        return new NfseDpsSigner(chave, certificado, algoritmo);
                    }
                }
            }
            throw new AssinaturaException(
                    "Certificado de assinatura sem chave privada utilizável (nfse.assinatura.certificado-path)");
        } catch (AssinaturaException e) {
            throw e;
        } catch (Exception e) {
            throw new AssinaturaException(
                    "Não foi possível carregar o certificado de assinatura configurado "
                            + "(nfse.assinatura.certificado-path/senha): " + e.getClass().getSimpleName(), e);
        }
    }

    /** Assina o {@code infDPS} e devolve o XML completo com {@code Signature}. */
    public String assinar(String xmlDps) {
        return assinarElemento(xmlDps, "infDPS");
    }

    /** Assina o {@code infPedReg} do pedido de registro de evento (NFSE-10). */
    public String assinarPedidoEvento(String xmlPedRegEvento) {
        return assinarElemento(xmlPedRegEvento, "infPedReg");
    }

    private String assinarElemento(String xml, String elemento) {
        try {
            Document documento = parseSeguro(xml);
            Element infDps = (Element) documento.getElementsByTagNameNS(NFSE_NAMESPACE, elemento).item(0);
            if (infDps == null) {
                throw new AssinaturaException("XML sem " + elemento + ": nada para assinar");
            }
            String id = infDps.getAttribute("Id");
            if (id == null || id.isBlank()) {
                throw new AssinaturaException(elemento + " sem atributo Id: Reference da assinatura impossível");
            }
            infDps.setIdAttribute("Id", true);

            XMLSignatureFactory factory = XMLSignatureFactory.getInstance("DOM");
            List<Transform> transforms = List.of(
                    factory.newTransform(Transform.ENVELOPED, (TransformParameterSpec) null),
                    factory.newTransform(CanonicalizationMethod.INCLUSIVE, (TransformParameterSpec) null));
            Reference reference = factory.newReference(
                    "#" + id, factory.newDigestMethod(algoritmo.digest, null), transforms, null, null);
            SignedInfo signedInfo = factory.newSignedInfo(
                    factory.newCanonicalizationMethod(
                            CanonicalizationMethod.INCLUSIVE, (C14NMethodParameterSpec) null),
                    factory.newSignatureMethod(algoritmo.assinatura, null),
                    List.of(reference));
            KeyInfoFactory keyInfoFactory = factory.getKeyInfoFactory();
            X509Data x509Data = keyInfoFactory.newX509Data(List.of(certificado));
            KeyInfo keyInfo = keyInfoFactory.newKeyInfo(List.of(x509Data));
            XMLSignature signature = factory.newXMLSignature(signedInfo, keyInfo);

            DOMSignContext contexto = new DOMSignContext(chavePrivada, documento.getDocumentElement());
            // Padrão NFS-e: <Signature xmlns="...xmldsig#">, sem prefixo ds:.
            contexto.setDefaultNamespacePrefix("");
            signature.sign(contexto);
            return serializar(documento);
        } catch (AssinaturaException e) {
            throw e;
        } catch (Exception e) {
            throw new AssinaturaException("Falha ao assinar o XML da NFS-e: " + e.getMessage(), e);
        }
    }

    private Document parseSeguro(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        return factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
    }

    private String serializar(Document documento) throws Exception {
        TransformerFactory factory = TransformerFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
        var transformer = factory.newTransformer();
        transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no");
        transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
        // Sem indentação: espaço injetado mudaria a forma canônica assinada.
        StringWriter writer = new StringWriter();
        transformer.transform(new DOMSource(documento), new StreamResult(writer));
        return writer.toString();
    }

    /** Algoritmo de assinatura/digest: padrão do manual ou opção explícita. */
    public enum Algoritmo {
        SHA1(SignatureMethod.RSA_SHA1, DigestMethod.SHA1),
        SHA256(SignatureMethod.RSA_SHA256, DigestMethod.SHA256);

        private final String assinatura;
        private final String digest;

        Algoritmo(String assinatura, String digest) {
            this.assinatura = assinatura;
            this.digest = digest;
        }
    }

    /** Erro controlado de assinatura: configuração ou XML, nunca 500 genérico. */
    public static class AssinaturaException extends IllegalStateException {
        public AssinaturaException(String mensagem) {
            super(mensagem);
        }

        public AssinaturaException(String mensagem, Throwable causa) {
            super(mensagem, causa);
        }
    }
}

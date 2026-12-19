package com.example.nfse.layout;

import com.example.nfse.domain.Dps;
import java.io.StringReader;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.SchemaFactory;
import org.xml.sax.InputSource;

/**
 * Adaptador do leiaute 1.02 (NT 009) da DPS — NFSE-05.
 *
 * <p>Mapeia a DPS canônica para o XML na ordem do XSD oficial versionado
 * em {@code xsd/nfse/v1.02/} e valida antes de devolver. Escopo do MVP:
 * prestador emitente ({@code tpEmit=1}) e NFS-e regular
 * ({@code finNFSe=0}). Destinatário na raiz da DPS, após o tomador
 * (NT 009 item 2.11): ausente é {@code indDest=0}; informado é
 * {@code indDest=1} com o grupo {@code dest}. IBS/CBS (NFSE-06):
 * CST/cClassTrib em {@code IBSCBS/valores/trib}, fora do grupo detalhado
 * {@code gIBSCBS}, que só entra quando informado explicitamente e nunca
 * nos CST 400/410/820 (NT 009 item 2.16). {@code tribFed/piscofins} só
 * quando informado (P7). Deduções vão para
 * {@code vAjusteBC/vAjusteBCISSQN} (grupo que, pela NT 009 item 2.3,
 * substituiu o antigo {@code vDedRed}).
 */
public class NfseLayoutV102Adapter implements NfseLayoutPort {

    private static final String XSD = "/xsd/nfse/v1.02/DPS_v1.02.xsd";
    private static final DateTimeFormatter DH_EMI = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

    @Override
    public String versao() {
        return "1.02";
    }

    @Override
    public String gerarXml(Dps dps, Parametros p) {
        StringBuilder xml = new StringBuilder(1024);
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        xml.append("<DPS xmlns=\"http://www.sped.fazenda.gov.br/nfse\" versao=\"1.02\">");
        xml.append("<infDPS Id=\"").append(idDps(dps, p)).append("\">");
        tag(xml, "tpAmb", p.producao() ? "1" : "2");
        tag(xml, "dhEmi", DH_EMI.format(p.dhEmi()));
        tag(xml, "verAplic", p.verAplic());
        tag(xml, "serie", p.serie());
        tag(xml, "nDPS", Long.toString(p.numero()));
        tag(xml, "dCompet", dps.servico().dataPrestacao().toString());
        tag(xml, "tpEmit", "1");
        tag(xml, "finNFSe", "0");
        tag(xml, "cLocEmi", dps.prestador().codigoMunicipio());
        prestador(xml, dps, p);
        tomador(xml, dps);
        destinatario(xml, dps);
        servico(xml, dps);
        valores(xml, dps, p);
        ibsCbs(xml, dps);
        xml.append("</infDPS></DPS>");
        String resultado = xml.toString();
        validar(resultado);
        return resultado;
    }

    @Override
    public void validar(String xml) {
        try {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            var documento = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));

            var schemaFactory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
            schemaFactory.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            schemaFactory.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "file");
            var schema = schemaFactory.newSchema(getClass().getResource(XSD));
            schema.newValidator().validate(new javax.xml.transform.dom.DOMSource(documento));
        } catch (Exception e) {
            throw new XmlInvalidoException("XML da DPS fora do leiaute 1.02: " + e.getMessage(), e);
        }
    }

    private void prestador(StringBuilder xml, Dps dps, Parametros p) {
        var prest = dps.prestador();
        xml.append("<prest>");
        tag(xml, "CNPJ", prest.cnpj());
        if (prest.inscricaoMunicipal() != null) {
            tag(xml, "IM", prest.inscricaoMunicipal());
        }
        tag(xml, "xNome", prest.nome());
        xml.append("<regTrib>");
        tag(xml, "opSimpNac", Integer.toString(p.opSimpNac()));
        tag(xml, "regEspTrib", Integer.toString(p.regEspTrib()));
        xml.append("</regTrib></prest>");
    }

    private void tomador(StringBuilder xml, Dps dps) {
        var toma = dps.tomador();
        xml.append("<toma>");
        tag(xml, toma.tipoDocumento().name(), toma.documento());
        tag(xml, "xNome", toma.nome());
        if (toma.email() != null) {
            tag(xml, "email", toma.email());
        }
        xml.append("</toma>");
    }

    private void destinatario(StringBuilder xml, Dps dps) {
        var dest = dps.destinatario();
        tag(xml, "indDest", dest == null ? "0" : "1");
        if (dest == null) {
            return;
        }
        xml.append("<dest>");
        tag(xml, dest.tipoDocumento().name(), dest.documento());
        tag(xml, "xNome", dest.nome());
        if (dest.email() != null) {
            tag(xml, "email", dest.email());
        }
        xml.append("</dest>");
    }

    private void servico(StringBuilder xml, Dps dps) {
        var serv = dps.servico();
        xml.append("<serv><locPrest>");
        tag(xml, "cLocPrestacao", serv.codigoMunicipioPrestacao());
        xml.append("</locPrest><cServ>");
        tag(xml, "cTribNac", serv.codigoTributacaoNacional());
        if (serv.codigoTributacaoMunicipal() != null) {
            tag(xml, "cTribMun", serv.codigoTributacaoMunicipal());
        }
        tag(xml, "xDescServ", serv.descricao());
        xml.append("</cServ></serv>");
    }

    private void valores(StringBuilder xml, Dps dps, Parametros p) {
        var valores = dps.valores();
        var iss = dps.tributacao().iss();
        xml.append("<valores><vServPrest>");
        tag(xml, "vServ", dinheiro(valores.valorServico()));
        xml.append("</vServPrest>");
        if (valores.descontoIncondicionado().signum() > 0) {
            xml.append("<vDescCondIncond>");
            tag(xml, "vDescIncond", dinheiro(valores.descontoIncondicionado()));
            xml.append("</vDescCondIncond>");
        }
        if (valores.valorDeducoes().signum() > 0) {
            xml.append("<vAjusteBC>");
            tag(xml, "vAjusteBCISSQN", dinheiro(valores.valorDeducoes()));
            xml.append("</vAjusteBC>");
        }
        xml.append("<trib><tribMun>");
        tag(xml, "tribISSQN", Integer.toString(p.tribIssqn()));
        tag(xml, "tpRetISSQN", iss.retido() ? "2" : "1");
        tag(xml, "pAliq", dinheiro(iss.aliquota()));
        xml.append("</tribMun>");
        var pisCofins = dps.tributacao().pisCofins();
        if (pisCofins != null) {
            xml.append("<tribFed><piscofins>");
            tag(xml, "CST", pisCofins.cst());
            tag(xml, "vPis", dinheiro(pisCofins.valorPis()));
            tag(xml, "vCofins", dinheiro(pisCofins.valorCofins()));
            xml.append("</piscofins></tribFed>");
        }
        xml.append("<totTrib>");
        tag(xml, "indTotTrib", "0");
        xml.append("</totTrib></trib></valores>");
    }

    private void ibsCbs(StringBuilder xml, Dps dps) {
        var ibsCbs = dps.tributacao().ibsCbs();
        if (ibsCbs == null) {
            return;
        }
        xml.append("<IBSCBS>");
        if (ibsCbs.usoConsumoPessoal() != null) {
            tag(xml, "indFinal", ibsCbs.usoConsumoPessoal() ? "1" : "0");
        }
        if (ibsCbs.codigoIndicadorOperacao() != null) {
            tag(xml, "cIndOp", ibsCbs.codigoIndicadorOperacao());
        }
        xml.append("<valores><trib>");
        tag(xml, "CST", ibsCbs.cst());
        tag(xml, "cClassTrib", ibsCbs.cClassTrib());
        var detalhe = ibsCbs.detalhe();
        if (detalhe != null) {
            xml.append("<gIBSCBS>");
            if (detalhe.codigoCreditoPresumido() != null) {
                tag(xml, "cCredPres", detalhe.codigoCreditoPresumido());
            }
            if (detalhe.tributacaoRegular() != null) {
                xml.append("<gTribRegular>");
                tag(xml, "CSTReg", detalhe.tributacaoRegular().cst());
                tag(xml, "cClassTribReg", detalhe.tributacaoRegular().cClassTrib());
                xml.append("</gTribRegular>");
            }
            if (detalhe.diferimento() != null) {
                xml.append("<gDif>");
                tag(xml, "pDifUF", dinheiro(detalhe.diferimento().percentualUf()));
                tag(xml, "pDifMun", dinheiro(detalhe.diferimento().percentualMunicipio()));
                tag(xml, "pDifCBS", dinheiro(detalhe.diferimento().percentualCbs()));
                xml.append("</gDif>");
            }
            xml.append("</gIBSCBS>");
        }
        xml.append("</trib></valores></IBSCBS>");
    }

    /** Regra do TSIdDPS no XSD: DPS + município (7) + tipo inscrição (2=CNPJ) + CNPJ (14) + série (5) + número (15). */
    private String idDps(Dps dps, Parametros p) {
        return "DPS" + dps.prestador().codigoMunicipio() + "2" + dps.prestador().cnpj()
                + pad(p.serie(), 5) + pad(Long.toString(p.numero()), 15);
    }

    private static String pad(String valor, int tamanho) {
        return "0".repeat(tamanho - valor.length()) + valor;
    }

    private static String dinheiro(BigDecimal valor) {
        return valor.setScale(2).toPlainString();
    }

    private static void tag(StringBuilder xml, String nome, String valor) {
        xml.append('<').append(nome).append('>')
                .append(valor.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"))
                .append("</").append(nome).append('>');
    }
}

package com.example.nfse.application;

import com.example.nfse.domain.Dps;
import com.example.nfse.layout.NfseLayoutPort;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Fluxo {@code XML_ONLY} da NFSE-04: monta a DPS canônica com o prestador
 * configurado no servidor, seleciona o adaptador pela configuração e
 * devolve o XML gerado e validado. Não assina, não transmite e não
 * persiste nada.
 */
public class NfseXmlService {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private final Properties properties;
    private final Map<String, NfseLayoutPort> adaptadores;
    private final Dps.Prestador prestador;
    private final AtomicLong proximoNumero;

    public NfseXmlService(Properties properties, List<NfseLayoutPort> adaptadores) {
        this.properties = properties;
        this.adaptadores = adaptadores.stream()
                .collect(Collectors.toUnmodifiableMap(NfseLayoutPort::versao, Function.identity()));
        if (!this.adaptadores.containsKey(properties.layout().version())) {
            throw new IllegalStateException("nfse.layout.version não suportada: "
                    + properties.layout().version() + " (suportadas: " + this.adaptadores.keySet() + ")");
        }
        var p = properties.prestador();
        this.prestador = new Dps.Prestador(p.cnpj(), p.nome(), p.inscricaoMunicipal(), p.codigoMunicipio());
        // Valida série/códigos de emissão já na subida, sem presumir regra fiscal.
        parametros(OffsetDateTime.now(FUSO), properties.emissao().numeroInicial());
        this.proximoNumero = new AtomicLong(properties.emissao().numeroInicial());
    }

    public Resultado gerarXml(String referenciaExterna, Dps.Tomador tomador, Dps.Tomador destinatario,
                              Dps.Servico servico, Dps.Valores valores, Dps.Tributacao tributacao,
                              String versaoOverride) {
        NfseLayoutPort adaptador = adaptador(versaoOverride);
        Dps dps = new Dps(referenciaExterna, prestador, tomador, destinatario, servico, valores, tributacao);
        long numero = proximoNumero.getAndIncrement();
        String xml = adaptador.gerarXml(dps, parametros(OffsetDateTime.now(FUSO), numero));
        return new Resultado(referenciaExterna, adaptador.versao(), properties.ambiente().name(),
                properties.emissao().serie(), numero, xml);
    }

    private NfseLayoutPort adaptador(String versaoOverride) {
        if (versaoOverride == null) {
            return adaptadores.get(properties.layout().version());
        }
        if (!properties.layout().allowRequestOverride()) {
            throw new IllegalArgumentException(
                    "Override de versão desabilitado (nfse.layout.allow-request-override=false)");
        }
        NfseLayoutPort adaptador = adaptadores.get(versaoOverride.trim());
        if (adaptador == null) {
            throw new IllegalArgumentException("Versão de leiaute não suportada: " + versaoOverride
                    + " (suportadas: " + adaptadores.keySet() + ")");
        }
        return adaptador;
    }

    private NfseLayoutPort.Parametros parametros(OffsetDateTime dhEmi, long numero) {
        var e = properties.emissao();
        return new NfseLayoutPort.Parametros(
                properties.ambiente() == Ambiente.PRODUCAO,
                dhEmi, e.serie(), numero, e.verAplic(), e.opSimpNac(), e.regEspTrib(), e.tribIssqn());
    }

    public enum Ambiente { PRODUCAO_RESTRITA, PRODUCAO }

    public record Resultado(String referenciaExterna, String layoutVersion, String ambiente,
                            String serie, long numero, String xml) {
    }

    /**
     * Configuração do servidor (contrato NFSE-04): versão e ambiente só
     * aqui, nunca no payload. Os defaults em {@code application.yml} são
     * fictícios, apenas para teste local do XML.
     */
    @ConfigurationProperties(prefix = "nfse")
    public record Properties(Ambiente ambiente, Layout layout, Prestador prestador, Emissao emissao) {

        public record Layout(String version, boolean allowRequestOverride) {
        }

        public record Prestador(String cnpj, String nome, String inscricaoMunicipal, String codigoMunicipio) {
        }

        public record Emissao(String serie, long numeroInicial, String verAplic,
                              int opSimpNac, int regEspTrib, int tribIssqn) {
        }
    }
}

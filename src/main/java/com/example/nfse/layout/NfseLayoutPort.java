package com.example.nfse.layout;

import com.example.nfse.domain.Dps;
import java.time.OffsetDateTime;
import java.util.Objects;

/**
 * Porta de leiaute da NFS-e (regra transversal da NFSE-02): um adaptador
 * por versão, mesma interface. A versão ativa vem de configuração
 * ({@code nfse.layout.version}); nenhum {@code if} de versão fora do
 * registro de adaptadores.
 */
public interface NfseLayoutPort {

    String versao();

    /** Gera o XML da DPS e valida contra o XSD da versão antes de devolver. */
    String gerarXml(Dps dps, Parametros parametros);

    /** Valida um XML contra o XSD da versão; rejeita DOCTYPE/XXE. */
    void validar(String xml);

    /**
     * Dados de emissão gerados/configurados no servidor — nunca vêm do
     * payload público (contrato da NFSE-04): ambiente, série e número da
     * DPS, versão do aplicativo e códigos de regime/tributação do
     * prestador, sempre explícitos, sem valor fiscal presumido.
     */
    record Parametros(
            boolean producao,
            OffsetDateTime dhEmi,
            String serie,
            long numero,
            String verAplic,
            int opSimpNac,
            int regEspTrib,
            int tribIssqn) {

        public Parametros {
            Objects.requireNonNull(dhEmi, "parametros.dhEmi");
            if (serie == null || !serie.matches("[0-9]{1,5}")) {
                throw new IllegalArgumentException("parametros.serie deve ter de 1 a 5 dígitos");
            }
            if (numero <= 0) {
                throw new IllegalArgumentException("parametros.numero deve ser positivo");
            }
            if (verAplic == null || verAplic.isBlank() || verAplic.length() > 20) {
                throw new IllegalArgumentException("parametros.verAplic é obrigatório (até 20 caracteres)");
            }
            if (opSimpNac < 1 || opSimpNac > 3) {
                throw new IllegalArgumentException("parametros.opSimpNac fora da faixa do leiaute (1 a 3)");
            }
            if (regEspTrib < 0 || regEspTrib > 9) {
                throw new IllegalArgumentException("parametros.regEspTrib fora da faixa do leiaute (0 a 9)");
            }
            if (tribIssqn < 1 || tribIssqn > 4) {
                throw new IllegalArgumentException("parametros.tribIssqn fora da faixa do leiaute (1 a 4)");
            }
        }
    }

    /** XML fora do XSD da versão: erro de cliente classificado, não 500 genérico. */
    class XmlInvalidoException extends IllegalArgumentException {
        public XmlInvalidoException(String mensagem, Throwable causa) {
            super(mensagem, causa);
        }
    }
}

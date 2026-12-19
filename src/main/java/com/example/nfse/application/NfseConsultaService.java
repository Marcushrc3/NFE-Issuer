package com.example.nfse.application;

import com.example.nfse.transmission.NfseSefinClient;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Consulta de NFS-e e evento específico (NFSE-09), opt-in pela mesma
 * configuração da transmissão e restrita à Produção Restrita nesta etapa.
 * Ambiente, versão e certificado são do servidor; nada disso vem da
 * requisição. Não encontrado e falha de comunicação são estados distintos.
 */
public class NfseConsultaService {

    private final Optional<NfseSefinClient> cliente;
    private final NfseXmlService.Properties properties;

    public NfseConsultaService(Optional<NfseSefinClient> cliente,
                               NfseXmlService.Properties properties) {
        this.cliente = Objects.requireNonNull(cliente);
        this.properties = Objects.requireNonNull(properties);
    }

    public Resultado consultarNfse(String chaveAcesso) {
        var consulta = sefin().consultarNfse(chaveAcesso);
        return new Resultado(consulta.status().name(), properties.layout().version(),
                properties.ambiente().name(), consulta.chaveAcesso(), consulta.idDps(),
                consulta.nfseXml(), List.of(), consulta.httpStatus(), consulta.erros(),
                consulta.alertas());
    }

    public Resultado consultarEvento(String chaveAcesso, String tipoEvento, int numSeqEvento) {
        var consulta = sefin().consultarEvento(chaveAcesso, tipoEvento, numSeqEvento);
        return new Resultado(consulta.status().name(), properties.layout().version(),
                properties.ambiente().name(), consulta.chaveAcesso(), null, null,
                consulta.eventos(), consulta.httpStatus(), consulta.erros(), consulta.alertas());
    }

    private NfseSefinClient sefin() {
        NfseSefinClient sefin = cliente.orElseThrow(() -> new IllegalStateException(
                "Consulta desligada: defina nfse.transmissao.enabled=true e o certificado "
                        + "A1 no servidor (ambiente/cofre) para consultar em Produção Restrita"));
        if (properties.ambiente() != NfseXmlService.Ambiente.PRODUCAO_RESTRITA) {
            throw new IllegalStateException(
                    "NFSE-09 consulta apenas em PRODUCAO_RESTRITA; produção não habilitada");
        }
        return sefin;
    }

    public record Resultado(String status, String layoutVersion, String ambiente,
                            String chaveAcesso, String idDps, String nfseXml,
                            List<NfseSefinClient.Evento> eventos, int httpStatusSefin,
                            List<NfseSefinClient.Mensagem> erros,
                            List<NfseSefinClient.Mensagem> alertas) {
    }
}

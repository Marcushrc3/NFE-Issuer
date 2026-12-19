package com.example.nfse.application;

import com.example.nfse.domain.Dps;
import com.example.nfse.transmission.NfseSefinClient;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Emissão em Produção Restrita (NFSE-08): gera, assina e transmite a DPS
 * para a Sefin Nacional. Opt-in por configuração
 * ({@code nfse.transmissao.enabled=false} por padrão) e restrito ao
 * ambiente {@code PRODUCAO_RESTRITA} nesta etapa — produção exige
 * autorização e tarefa próprias (NFSE-16).
 *
 * <p>Idempotência mínima em memória por {@code Idempotency-Key}: mesma
 * chave + mesmo payload devolve o resultado já obtido sem retransmitir;
 * mesma chave + payload diferente é rejeitado. Persistência, numeração
 * durável e reconciliação são da NFSE-11/12.
 */
public class NfseEmissaoService {

    private final NfseXmlService xmlService;
    private final Optional<NfseSefinClient> cliente;
    private final NfseXmlService.Ambiente ambiente;
    private final Map<String, Registro> registros = new ConcurrentHashMap<>();

    public NfseEmissaoService(NfseXmlService xmlService, Optional<NfseSefinClient> cliente,
                              NfseXmlService.Ambiente ambiente) {
        this.xmlService = Objects.requireNonNull(xmlService);
        this.cliente = Objects.requireNonNull(cliente);
        this.ambiente = Objects.requireNonNull(ambiente);
    }

    public synchronized Resultado emitir(String idempotencyKey, String referenciaExterna,
                                         Dps.Tomador tomador, Dps.Tomador destinatario,
                                         Dps.Servico servico, Dps.Valores valores,
                                         Dps.Tributacao tributacao, String versaoOverride) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("Header Idempotency-Key é obrigatório na emissão");
        }
        NfseSefinClient sefin = cliente.orElseThrow(() -> new IllegalStateException(
                "Transmissão desligada: defina nfse.transmissao.enabled=true e o certificado "
                        + "A1 no servidor (ambiente/cofre) para emitir em Produção Restrita"));
        if (ambiente != NfseXmlService.Ambiente.PRODUCAO_RESTRITA) {
            throw new IllegalStateException(
                    "NFSE-08 transmite apenas em PRODUCAO_RESTRITA; produção não habilitada");
        }
        String fingerprint = String.join("|", referenciaExterna, String.valueOf(tomador),
                String.valueOf(destinatario), String.valueOf(servico), String.valueOf(valores),
                String.valueOf(tributacao), String.valueOf(versaoOverride));
        Registro anterior = registros.get(idempotencyKey);
        if (anterior != null) {
            if (!anterior.fingerprint().equals(fingerprint)) {
                throw new IllegalArgumentException(
                        "Idempotency-Key já usada com payload diferente");
            }
            return anterior.resultado();
        }
        var assinado = xmlService.gerarXmlAssinado(referenciaExterna, tomador, destinatario,
                servico, valores, tributacao, versaoOverride);
        NfseSefinClient.Resultado transmissao = sefin.transmitir(assinado.xml());
        Resultado resultado = new Resultado(transmissao.status().name(), referenciaExterna,
                assinado.layoutVersion(), assinado.ambiente(), assinado.serie(), assinado.numero(),
                transmissao.chaveAcesso(), transmissao.idDps(), transmissao.nfseXml(),
                transmissao.httpStatus(), transmissao.erros(), transmissao.alertas());
        registros.put(idempotencyKey, new Registro(fingerprint, resultado));
        return resultado;
    }

    private record Registro(String fingerprint, Resultado resultado) {
    }

    public record Resultado(String status, String referenciaExterna, String layoutVersion,
                            String ambiente, String serie, long numero, String chaveAcesso,
                            String idDps, String nfseXml, int httpStatusSefin,
                            List<NfseSefinClient.Mensagem> erros,
                            List<NfseSefinClient.Mensagem> alertas) {
    }
}

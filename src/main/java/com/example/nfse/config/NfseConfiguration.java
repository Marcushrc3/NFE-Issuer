package com.example.nfse.config;

import com.example.nfse.application.NfseCancelamentoService;
import com.example.nfse.application.NfseConsultaService;
import com.example.nfse.application.NfseEmissaoService;
import com.example.nfse.application.NfseXmlService;
import com.example.nfse.layout.NfseLayoutPort;
import com.example.nfse.layout.NfseLayoutV102Adapter;
import com.example.nfse.signature.NfseDpsSigner;
import com.example.nfse.transmission.NfseSefinClient;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Registro de adaptadores da NFS-e: único ponto que conhece as versões. */
@Configuration
@EnableConfigurationProperties(NfseXmlService.Properties.class)
public class NfseConfiguration {

    @Bean
    NfseLayoutPort nfseLayoutV102Adapter() {
        return new NfseLayoutV102Adapter();
    }

    @Bean
    Optional<NfseDpsSigner> nfseDpsSigner(NfseXmlService.Properties properties) {
        var assinatura = properties.assinatura();
        if (assinatura == null || assinatura.certificadoPath() == null
                || assinatura.certificadoPath().isBlank()) {
            // Sem certificado: XML_ONLY segue funcionando; assinar falha
            // com erro controlado no service (NFSE-07).
            return Optional.empty();
        }
        char[] senha = assinatura.certificadoSenha() == null
                ? new char[0] : assinatura.certificadoSenha().toCharArray();
        var algoritmo = assinatura.algoritmo() == null
                ? NfseDpsSigner.Algoritmo.SHA1 : assinatura.algoritmo();
        return Optional.of(NfseDpsSigner.carregar(Path.of(assinatura.certificadoPath()), senha, algoritmo));
    }

    @Bean
    Optional<NfseSefinClient> nfseSefinClient(NfseXmlService.Properties properties) {
        var transmissao = properties.transmissao();
        if (transmissao == null || !transmissao.enabled()) {
            return Optional.empty(); // opt-in: padrão desligado (NFSE-08)
        }
        var assinatura = properties.assinatura();
        if (assinatura == null || assinatura.certificadoPath() == null
                || assinatura.certificadoPath().isBlank()) {
            throw new IllegalStateException(
                    "nfse.transmissao.enabled=true exige o certificado A1 configurado "
                            + "(NFSE_CERTIFICADO_PATH/SENHA, ambiente/cofre) para mTLS");
        }
        char[] senha = assinatura.certificadoSenha() == null
                ? new char[0] : assinatura.certificadoSenha().toCharArray();
        long timeout = transmissao.timeoutSegundos() > 0 ? transmissao.timeoutSegundos() : 30;
        return Optional.of(NfseSefinClient.criar(URI.create(transmissao.baseUrl()),
                Path.of(assinatura.certificadoPath()), senha, Duration.ofSeconds(timeout)));
    }

    @Bean
    NfseEmissaoService nfseEmissaoService(NfseXmlService xmlService,
                                          Optional<NfseSefinClient> cliente,
                                          NfseXmlService.Properties properties) {
        return new NfseEmissaoService(xmlService, cliente, properties.ambiente());
    }

    @Bean
    NfseConsultaService nfseConsultaService(Optional<NfseSefinClient> cliente,
                                            NfseXmlService.Properties properties) {
        return new NfseConsultaService(cliente, properties);
    }

    @Bean
    NfseCancelamentoService nfseCancelamentoService(Optional<NfseSefinClient> cliente,
                                                    Optional<NfseDpsSigner> assinador,
                                                    NfseXmlService.Properties properties) {
        return new NfseCancelamentoService(cliente, assinador, properties);
    }

    @Bean
    NfseXmlService nfseXmlService(NfseXmlService.Properties properties, List<NfseLayoutPort> adaptadores,
                                  Optional<NfseDpsSigner> assinador) {
        return new NfseXmlService(properties, adaptadores, assinador);
    }
}

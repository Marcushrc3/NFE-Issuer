package com.example.nfse.config;

import com.example.nfse.application.NfseXmlService;
import com.example.nfse.layout.NfseLayoutPort;
import com.example.nfse.layout.NfseLayoutV102Adapter;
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
    NfseXmlService nfseXmlService(NfseXmlService.Properties properties, List<NfseLayoutPort> adaptadores) {
        return new NfseXmlService(properties, adaptadores);
    }
}

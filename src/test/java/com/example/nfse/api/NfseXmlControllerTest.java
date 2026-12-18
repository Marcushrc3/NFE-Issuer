package com.example.nfse.api;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.nfe.NfeApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Fluxo XML_ONLY ponta a ponta com dados fictícios (NFSE-04). */
@SpringBootTest(classes = NfeApplication.class)
@AutoConfigureMockMvc
class NfseXmlControllerTest {

    private static final String PAYLOAD = """
            {
              "referenciaExterna": "pedido-123",
              "tomador": {
                "tipoDocumento": "CNPJ",
                "documento": "00000000000200",
                "nome": "Empresa Exemplo LTDA",
                "email": "financeiro@exemplo.com.br"
              },
              "servico": {
                "codigoTributacaoNacional": "010101",
                "codigoTributacaoMunicipal": "101",
                "descricao": "Desenvolvimento de software",
                "codigoMunicipioPrestacao": "3304557",
                "dataPrestacao": "2026-12-17"
              },
              "valores": { "valorServico": 1500.00, "descontoIncondicionado": 0.00, "valorDeducoes": 0.00 },
              "tributacao": {
                "iss": { "retido": false, "aliquota": 5.00 },
                "ibsCbs": { "cst": "000", "cClassTrib": "000001" }
              }
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void geraXmlValidadoComVersaoEAmbienteDaConfiguracao() throws Exception {
        mockMvc.perform(post("/api/v1/nfse/xml")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("XML_GERADO"))
                .andExpect(jsonPath("$.referenciaExterna").value("pedido-123"))
                .andExpect(jsonPath("$.layoutVersion").value("1.02"))
                .andExpect(jsonPath("$.ambiente").value("PRODUCAO_RESTRITA"))
                .andExpect(jsonPath("$.xml").value(containsString("<DPS")))
                .andExpect(jsonPath("$.xml").value(containsString("versao=\"1.02\"")));
    }

    @Test
    void rejeitaCampoDesconhecido() throws Exception {
        mockMvc.perform(post("/api/v1/nfse/xml")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD.replace("\"referenciaExterna\": \"pedido-123\"",
                                "\"referenciaExterna\": \"pedido-123\", \"ambiente\": \"PRODUCAO\"")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejeitaOverrideDeVersaoDesabilitado() throws Exception {
        mockMvc.perform(post("/api/v1/nfse/xml")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Nfse-Layout-Version", "1.01")
                        .content(PAYLOAD))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Override de versão desabilitado")));
    }

    @Test
    void rejeitaAmbienteComoParametroDaRequisicao() throws Exception {
        mockMvc.perform(post("/api/v1/nfse/xml?ambiente=PRODUCAO")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejeitaPayloadInvalido() throws Exception {
        mockMvc.perform(post("/api/v1/nfse/xml")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD.replace("\"valorServico\": 1500.00", "\"valorServico\": 0")))
                .andExpect(status().isBadRequest());
    }
}

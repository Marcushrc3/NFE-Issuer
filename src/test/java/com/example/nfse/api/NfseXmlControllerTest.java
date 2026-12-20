package com.example.nfse.api;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
    void geraXmlComDetalheIbsCbsDestinatarioEPisCofins() throws Exception {
        String payload = PAYLOAD
                .replace("\"servico\"", "\"destinatario\": {\"tipoDocumento\": \"CNPJ\","
                        + " \"documento\": \"00000000000300\", \"nome\": \"Destinatario Exemplo LTDA\"},"
                        + " \"servico\"")
                .replace("\"ibsCbs\": { \"cst\": \"000\", \"cClassTrib\": \"000001\" }",
                        "\"ibsCbs\": { \"cst\": \"000\", \"cClassTrib\": \"000001\","
                        + " \"codigoIndicadorOperacao\": \"010101\", \"usoConsumoPessoal\": false,"
                        + " \"detalhe\": { \"codigoCreditoPresumido\": \"01\" } },"
                        + " \"pisCofins\": { \"cst\": \"01\", \"valorPis\": 9.75, \"valorCofins\": 45.00 }");
        mockMvc.perform(post("/api/v1/nfse/xml")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.xml").value(containsString("<indDest>1</indDest>")))
                .andExpect(jsonPath("$.xml").value(containsString("<gIBSCBS>")))
                .andExpect(jsonPath("$.xml").value(containsString("<piscofins>")));
    }

    @Test
    void rejeitaDetalheIbsCbsNoCst400() throws Exception {
        String payload = PAYLOAD.replace(
                "\"ibsCbs\": { \"cst\": \"000\", \"cClassTrib\": \"000001\" }",
                "\"ibsCbs\": { \"cst\": \"400\", \"cClassTrib\": \"400001\","
                        + " \"detalhe\": { \"codigoCreditoPresumido\": \"01\" } }");
        mockMvc.perform(post("/api/v1/nfse/xml")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest());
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
    void emissaoSemTransmissaoHabilitadaEh503Explicito() throws Exception {
        mockMvc.perform(post("/api/v1/nfse/emissoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "teste-1")
                        .content(PAYLOAD))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(containsString("Transmissão desligada")));
    }

    @Test
    void emissaoSemIdempotencyKeyEhRejeitada() throws Exception {
        mockMvc.perform(post("/api/v1/nfse/emissoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD))
                .andExpect(status().isBadRequest());
    }

    @Test
    void consultaSemTransmissaoHabilitadaEh503Explicito() throws Exception {
        mockMvc.perform(get("/api/v1/nfse/33045570000000000100000000000000000000000000000001"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(containsString("Consulta desligada")));
    }

    @Test
    void consultaRejeitaParametroDesconhecido() throws Exception {
        mockMvc.perform(get("/api/v1/nfse/33045570000000000100000000000000000000000000000001?ambiente=PRODUCAO"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cancelamentoSemTransmissaoHabilitadaEh503Explicito() throws Exception {
        mockMvc.perform(post("/api/v1/nfse/33045570000000000100000000000000000000000000000001/cancelamentos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigoMotivo\":\"1\","
                                + "\"motivo\":\"Erro na emissao em teste de homologacao\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(containsString("Cancelamento desligado")));
    }

    @Test
    void cancelamentoRejeitaCampoDesconhecidoECodigoInvalido() throws Exception {
        String url = "/api/v1/nfse/33045570000000000100000000000000000000000000000001/cancelamentos";
        mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigoMotivo\":\"1\",\"motivo\":\"Erro na emissao em teste\","
                                + "\"ambiente\":\"PRODUCAO\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigoMotivo\":\"3\","
                                + "\"motivo\":\"Erro na emissao em teste de homologacao\"}"))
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

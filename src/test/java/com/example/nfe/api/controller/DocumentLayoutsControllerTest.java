package com.example.nfe.api.controller;

import com.example.nfe.api.dto.DocumentLayoutDto;
import com.example.nfe.api.dto.DocumentLayoutsResponse;
import com.example.nfe.api.dto.LayoutProfileDto;
import com.example.nfe.application.layout.LayoutProfileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DocumentLayoutsController.class)
class DocumentLayoutsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LayoutProfileService layoutProfileService;

    @Test
    void shouldListSupportedDocumentLayouts() throws Exception {
        when(layoutProfileService.listSupportedLayouts()).thenReturn(new DocumentLayoutsResponse(List.of(
                new DocumentLayoutDto("NFE", "SEFAZ", List.of(
                        new LayoutProfileDto("NFE_4_00_PL_010F", "4.00", "ACTIVE", true))),
                new DocumentLayoutDto("NFSE", "NATIONAL", List.of()))));

        mockMvc.perform(get("/api/v1/document-layouts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documents[0].documentType").value("NFE"))
                .andExpect(jsonPath("$.documents[0].provider").value("SEFAZ"))
                .andExpect(jsonPath("$.documents[0].profiles[0].id").value("NFE_4_00_PL_010F"))
                .andExpect(jsonPath("$.documents[0].profiles[0].version").value("4.00"))
                .andExpect(jsonPath("$.documents[0].profiles[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.documents[0].profiles[0].default").value(true))
                .andExpect(jsonPath("$.documents[1].documentType").value("NFSE"))
                .andExpect(jsonPath("$.documents[1].provider").value("NATIONAL"))
                .andExpect(jsonPath("$.documents[1].profiles").isEmpty());
    }

    @Test
    void shouldExposeCatalogDocumentationShape() throws Exception {
        when(layoutProfileService.listSupportedLayouts()).thenReturn(new DocumentLayoutsResponse(List.of(
                new DocumentLayoutDto("NFE", "SEFAZ", List.of(
                        new LayoutProfileDto("NFE_4_00_PL_010F", "4.00", "ACTIVE", true))))));

        mockMvc.perform(get("/api/v1/document-layouts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documents").isArray())
                .andExpect(jsonPath("$.documents[0].profiles[0].default").value(true));
    }
}

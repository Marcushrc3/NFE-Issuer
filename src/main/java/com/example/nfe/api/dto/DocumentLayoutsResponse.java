package com.example.nfe.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Catalog of supported document layouts.
 */
@Schema(description = "Catalog of supported document layouts.")
public record DocumentLayoutsResponse(
        @Schema(description = "Supported document type/provider combinations with their profiles.")
        List<DocumentLayoutDto> documents) {
}

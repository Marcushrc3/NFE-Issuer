package com.example.nfe.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * A document type and provider combination with its implemented profiles.
 */
@Schema(description = "A document type and provider combination with its implemented layout profiles.")
public record DocumentLayoutDto(
        @Schema(description = "Document type, e.g. NFE.", example = "NFE")
        String documentType,
        @Schema(description = "Provider that operates the document, e.g. SEFAZ.", example = "SEFAZ")
        String provider,
        @Schema(description = "Implemented profiles. Empty when the document/provider has no "
                + "functional implementation yet.")
        List<LayoutProfileDto> profiles) {
}

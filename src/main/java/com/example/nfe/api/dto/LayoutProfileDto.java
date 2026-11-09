package com.example.nfe.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A supported layout profile of a fiscal document.
 */
@Schema(description = "A supported layout profile of a fiscal document.")
public record LayoutProfileDto(
        @Schema(description = "Stable profile identifier, e.g. NFE_4_00_PL_010F.",
                example = "NFE_4_00_PL_010F")
        String id,
        @Schema(description = "Official layout version, e.g. 4.00.", example = "4.00")
        String version,
        @Schema(description = "Profile status: ACTIVE, DEPRECATED or DISABLED.", example = "ACTIVE")
        String status,
        @Schema(description = "True when this profile is the default for its document type and provider.")
        @JsonProperty("default")
        boolean defaultProfile) {
}

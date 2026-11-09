package com.example.nfe.api.controller;

import com.example.nfe.api.dto.DocumentLayoutsResponse;
import com.example.nfe.api.dto.ErrorResponse;
import com.example.nfe.application.layout.LayoutProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only catalog of supported document layouts.
 */
@RestController
@RequestMapping("/api/v1/document-layouts")
public class DocumentLayoutsController {

    private final LayoutProfileService layoutProfileService;

    public DocumentLayoutsController(LayoutProfileService layoutProfileService) {
        this.layoutProfileService = layoutProfileService;
    }

    @Operation(
            summary = "List supported document layouts",
            description = """
                    Returns the catalog of supported fiscal documents, providers and
                    layout profiles.

                    Only profiles with a functional implementation are listed. Today
                    NF-e (provider SEFAZ) is the only implemented document, exposed as
                    the profile NFE_4_00_PL_010F. The NFS-e/National slot is declared
                    with an empty profile list — it does not represent available
                    functionality.

                    Use the stable profile id to select a layout explicitly on emission
                    requests, or omit the selector (or send AUTO) to use the default
                    active profile deterministically.""")
    @ApiResponses({
            @ApiResponse(responseCode = "200",
                    description = "Catalog of supported document layouts."),
            @ApiResponse(responseCode = "500",
                    description = "Unexpected internal error.",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping
    public DocumentLayoutsResponse listSupportedLayouts() {
        return layoutProfileService.listSupportedLayouts();
    }
}

package com.example.nfe.domain.layout;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LayoutProfileResolverTest {

    private static final LayoutProfileResolver RESOLVER = new LayoutProfileResolver();

    private static final LayoutProfile ACTIVE_NFE = new LayoutProfile(
            "NFE_4_00_PL_010F", DocumentType.NFE, DocumentProvider.SEFAZ,
            "4.00", "PL_010f", LayoutProfileStatus.ACTIVE, true);

    @Test
    void shouldResolveExplicitProfileIdExactly() {
        LayoutProfile profile = RESOLVER.resolve(
                LayoutProfileCatalog.standard(), "NFE_4_00_PL_010F",
                DocumentType.NFE, DocumentProvider.SEFAZ);

        assertEquals("NFE_4_00_PL_010F", profile.id());
    }

    @Test
    void shouldResolveAutoSelectorToDefaultProfile() {
        LayoutProfile profile = RESOLVER.resolve(
                LayoutProfileCatalog.standard(), LayoutProfileResolver.AUTO_SELECTION,
                DocumentType.NFE, DocumentProvider.SEFAZ);

        assertEquals("NFE_4_00_PL_010F", profile.id());
    }

    @Test
    void shouldResolveOmittedSelectorToDefaultProfile() {
        LayoutProfile profile = RESOLVER.resolve(
                LayoutProfileCatalog.standard(), null,
                DocumentType.NFE, DocumentProvider.SEFAZ);

        assertEquals("NFE_4_00_PL_010F", profile.id());
    }

    @Test
    void shouldResolveBlankSelectorToDefaultProfile() {
        LayoutProfile profile = RESOLVER.resolve(
                LayoutProfileCatalog.standard(), "   ",
                DocumentType.NFE, DocumentProvider.SEFAZ);

        assertEquals("NFE_4_00_PL_010F", profile.id());
    }

    @Test
    void shouldRejectUnknownProfileId() {
        LayoutProfileResolutionException exception = assertThrows(
                LayoutProfileResolutionException.class,
                () -> RESOLVER.resolve(
                        LayoutProfileCatalog.standard(), "NFE_9_99_FAKE",
                        DocumentType.NFE, DocumentProvider.SEFAZ));

        assertTrue(exception.getMessage().contains("Unknown layout profile"));
    }

    @Test
    void shouldRejectProfileOfAnotherDocumentAndProviderAsIncompatible() {
        LayoutProfileResolutionException exception = assertThrows(
                LayoutProfileResolutionException.class,
                () -> RESOLVER.resolve(
                        LayoutProfileCatalog.standard(), "NFE_4_00_PL_010F",
                        DocumentType.NFSE, DocumentProvider.NATIONAL));

        assertTrue(exception.getMessage().contains("not compatible"));
    }

    @Test
    void shouldRejectAutoSelectionWhenNoDefaultProfileExists() {
        LayoutProfileResolutionException exception = assertThrows(
                LayoutProfileResolutionException.class,
                () -> RESOLVER.resolve(
                        LayoutProfileCatalog.standard(), LayoutProfileResolver.AUTO_SELECTION,
                        DocumentType.NFSE, DocumentProvider.NATIONAL));

        assertTrue(exception.getMessage().contains("No default layout profile"));
    }

    @Test
    void shouldRejectDisabledProfileEvenWhenExplicitlyRequested() {
        LayoutProfileCatalog catalog = catalogWith(true,
                ACTIVE_NFE,
                new LayoutProfile("NFE_4_00_PL_010G", DocumentType.NFE, DocumentProvider.SEFAZ,
                        "4.00", "PL_010g", LayoutProfileStatus.DISABLED, false));

        LayoutProfileResolutionException exception = assertThrows(
                LayoutProfileResolutionException.class,
                () -> RESOLVER.resolve(catalog, "NFE_4_00_PL_010G",
                        DocumentType.NFE, DocumentProvider.SEFAZ));

        assertTrue(exception.getMessage().contains("DISABLED"));
    }

    @Test
    void shouldResolveDeprecatedProfileWhenPolicyAllows() {
        LayoutProfileCatalog catalog = catalogWith(true,
                ACTIVE_NFE,
                new LayoutProfile("NFE_3_10_PL_009", DocumentType.NFE, DocumentProvider.SEFAZ,
                        "3.10", "PL_009", LayoutProfileStatus.DEPRECATED, false));

        LayoutProfile profile = RESOLVER.resolve(catalog, "NFE_3_10_PL_009",
                DocumentType.NFE, DocumentProvider.SEFAZ);

        assertEquals("NFE_3_10_PL_009", profile.id());
    }

    @Test
    void shouldRejectDeprecatedProfileWhenPolicyDisallows() {
        LayoutProfileCatalog catalog = catalogWith(false,
                ACTIVE_NFE,
                new LayoutProfile("NFE_3_10_PL_009", DocumentType.NFE, DocumentProvider.SEFAZ,
                        "3.10", "PL_009", LayoutProfileStatus.DEPRECATED, false));

        LayoutProfileResolutionException exception = assertThrows(
                LayoutProfileResolutionException.class,
                () -> RESOLVER.resolve(catalog, "NFE_3_10_PL_009",
                        DocumentType.NFE, DocumentProvider.SEFAZ));

        assertTrue(exception.getMessage().contains("DEPRECATED"));
    }

    @Test
    void shouldNeverSelectDeprecatedProfileThroughAutoResolution() {
        LayoutProfile deprecatedDefault = new LayoutProfile(
                "NFE_3_10_PL_009", DocumentType.NFE, DocumentProvider.SEFAZ,
                "3.10", "PL_009", LayoutProfileStatus.DEPRECATED, false);
        LayoutProfileCatalog catalog = catalogWith(true, ACTIVE_NFE, deprecatedDefault);

        LayoutProfile profile = RESOLVER.resolve(
                catalog, LayoutProfileResolver.AUTO_SELECTION,
                DocumentType.NFE, DocumentProvider.SEFAZ);

        assertEquals("NFE_4_00_PL_010F", profile.id());
    }

    private static LayoutProfileCatalog catalogWith(boolean allowDeprecated, LayoutProfile... profiles) {
        return new LayoutProfileCatalog(
                List.of(
                        new DocumentSlot(DocumentType.NFE, DocumentProvider.SEFAZ),
                        new DocumentSlot(DocumentType.NFSE, DocumentProvider.NATIONAL)),
                List.of(profiles),
                allowDeprecated);
    }
}

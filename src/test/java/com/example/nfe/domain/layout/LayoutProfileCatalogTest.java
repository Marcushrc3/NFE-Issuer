package com.example.nfe.domain.layout;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LayoutProfileCatalogTest {

    @Test
    void standardCatalogRegistersTheImplementedNfeProfile() {
        LayoutProfileCatalog catalog = LayoutProfileCatalog.standard();

        assertEquals(1, catalog.profiles().size());
        LayoutProfile profile = catalog.profiles().get(0);
        assertEquals("NFE_4_00_PL_010F", profile.id());
        assertEquals(DocumentType.NFE, profile.documentType());
        assertEquals(DocumentProvider.SEFAZ, profile.provider());
        assertEquals("4.00", profile.layoutVersion());
        assertEquals("PL_010f", profile.schemaPackage());
        assertEquals(LayoutProfileStatus.ACTIVE, profile.status());
        assertTrue(profile.defaultProfile());
    }

    @Test
    void standardCatalogDeclaresNfeSefazAndNfseNationalSlots() {
        LayoutProfileCatalog catalog = LayoutProfileCatalog.standard();

        assertEquals(List.of(
                        new DocumentSlot(DocumentType.NFE, DocumentProvider.SEFAZ),
                        new DocumentSlot(DocumentType.NFSE, DocumentProvider.NATIONAL)),
                catalog.documents());
    }

    @Test
    void standardCatalogHasNoDefaultProfileForUndeclaredSlot() {
        LayoutProfileCatalog catalog = LayoutProfileCatalog.standard();

        assertTrue(catalog.defaultProfile(DocumentType.NFSE, DocumentProvider.NATIONAL).isEmpty());
        assertTrue(catalog.defaultProfile(DocumentType.NFE, DocumentProvider.MUNICIPAL).isEmpty());
    }

    @Test
    void shouldFindRegisteredProfileById() {
        LayoutProfileCatalog catalog = LayoutProfileCatalog.standard();

        assertTrue(catalog.findById("NFE_4_00_PL_010F").isPresent());
        assertTrue(catalog.findById("NFE_9_99_FAKE").isEmpty());
    }

    @Test
    void shouldRejectDuplicateProfileIds() {
        LayoutProfile profile = new LayoutProfile(
                "NFE_4_00_PL_010F", DocumentType.NFE, DocumentProvider.SEFAZ,
                "4.00", "PL_010f", LayoutProfileStatus.ACTIVE, true);

        assertThrows(IllegalArgumentException.class,
                () -> new LayoutProfileCatalog(
                        List.of(new DocumentSlot(DocumentType.NFE, DocumentProvider.SEFAZ)),
                        List.of(profile, profile),
                        true));
    }

    @Test
    void shouldRejectTwoDefaultProfilesForTheSameSlot() {
        LayoutProfile first = new LayoutProfile(
                "NFE_4_00_PL_010F", DocumentType.NFE, DocumentProvider.SEFAZ,
                "4.00", "PL_010f", LayoutProfileStatus.ACTIVE, true);
        LayoutProfile second = new LayoutProfile(
                "NFE_4_00_PL_010G", DocumentType.NFE, DocumentProvider.SEFAZ,
                "4.00", "PL_010g", LayoutProfileStatus.ACTIVE, true);

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> new LayoutProfileCatalog(
                        List.of(new DocumentSlot(DocumentType.NFE, DocumentProvider.SEFAZ)),
                        List.of(first, second),
                        true));

        assertTrue(exception.getMessage().contains("Multiple default"));
    }

    @Test
    void shouldRejectDefaultProfileThatIsNotActive() {
        LayoutProfile disabledDefault = new LayoutProfile(
                "NFE_4_00_OLD", DocumentType.NFE, DocumentProvider.SEFAZ,
                "4.00", "PL_010f", LayoutProfileStatus.DISABLED, true);

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> new LayoutProfileCatalog(
                        List.of(new DocumentSlot(DocumentType.NFE, DocumentProvider.SEFAZ)),
                        List.of(disabledDefault),
                        true));

        assertTrue(exception.getMessage().contains("must be ACTIVE"));
    }

    @Test
    void shouldRejectProfileBelongingToUndeclaredSlot() {
        LayoutProfile profile = new LayoutProfile(
                "NFE_4_00_PL_010F", DocumentType.NFE, DocumentProvider.MUNICIPAL,
                "4.00", "PL_010f", LayoutProfileStatus.ACTIVE, false);

        assertThrows(IllegalArgumentException.class,
                () -> new LayoutProfileCatalog(
                        List.of(new DocumentSlot(DocumentType.NFE, DocumentProvider.SEFAZ)),
                        List.of(profile),
                        true));
    }

    @Test
    void shouldRejectDuplicateDocumentSlots() {
        DocumentSlot slot = new DocumentSlot(DocumentType.NFE, DocumentProvider.SEFAZ);

        assertThrows(IllegalArgumentException.class,
                () -> new LayoutProfileCatalog(List.of(slot, slot), List.of(), true));
    }

    @Test
    void shouldExposeDeprecatedExplicitSelectionPolicy() {
        assertTrue(LayoutProfileCatalog.standard().allowDeprecatedExplicitSelection());

        LayoutProfileCatalog strict = new LayoutProfileCatalog(
                List.of(new DocumentSlot(DocumentType.NFE, DocumentProvider.SEFAZ)),
                List.of(new LayoutProfile("NFE_4_00_PL_010F", DocumentType.NFE,
                        DocumentProvider.SEFAZ, "4.00", "PL_010f",
                        LayoutProfileStatus.ACTIVE, true)),
                false);

        assertFalse(strict.allowDeprecatedExplicitSelection());
    }
}

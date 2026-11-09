package com.example.nfe.domain.layout;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LayoutProfileTest {

    @Test
    void shouldExposeAllRegisteredAttributes() {
        LayoutProfile profile = new LayoutProfile(
                "NFE_4_00_PL_010F", DocumentType.NFE, DocumentProvider.SEFAZ,
                "4.00", "PL_010f", LayoutProfileStatus.ACTIVE, true);

        assertEquals("NFE_4_00_PL_010F", profile.id());
        assertEquals(DocumentType.NFE, profile.documentType());
        assertEquals(DocumentProvider.SEFAZ, profile.provider());
        assertEquals("4.00", profile.layoutVersion());
        assertEquals("PL_010f", profile.schemaPackage());
        assertEquals(LayoutProfileStatus.ACTIVE, profile.status());
        assertTrue(profile.defaultProfile());
    }

    @Test
    void shouldAllowNonDefaultProfile() {
        LayoutProfile profile = new LayoutProfile(
                "NFE_4_00_OTHER", DocumentType.NFE, DocumentProvider.SEFAZ,
                "4.00", "PL_010f", LayoutProfileStatus.DEPRECATED, false);

        assertFalse(profile.defaultProfile());
        assertEquals(LayoutProfileStatus.DEPRECATED, profile.status());
    }

    @Test
    void shouldRejectBlankId() {
        assertThrows(IllegalArgumentException.class,
                () -> new LayoutProfile(" ", DocumentType.NFE, DocumentProvider.SEFAZ,
                        "4.00", "PL_010f", LayoutProfileStatus.ACTIVE, true));
    }

    @Test
    void shouldRejectBlankLayoutVersion() {
        assertThrows(IllegalArgumentException.class,
                () -> new LayoutProfile("NFE_4_00_PL_010F", DocumentType.NFE, DocumentProvider.SEFAZ,
                        "", "PL_010f", LayoutProfileStatus.ACTIVE, true));
    }

    @Test
    void shouldRejectBlankSchemaPackage() {
        assertThrows(IllegalArgumentException.class,
                () -> new LayoutProfile("NFE_4_00_PL_010F", DocumentType.NFE, DocumentProvider.SEFAZ,
                        "4.00", null, LayoutProfileStatus.ACTIVE, true));
    }
}

package com.example.nfe.domain.layout;

/**
 * A (document type, provider) position in the layout catalog.
 * <p>
 * Slots may exist with no profiles yet — they describe the platform surface
 * without announcing implementations that do not exist.
 */
public record DocumentSlot(DocumentType documentType, DocumentProvider provider) {
}

package com.example.nfe.domain.layout;

/**
 * Immutable layout profile: a stable identity that binds a fiscal document
 * type and provider to a concrete layout version and the schema package used
 * to validate documents of that layout.
 * <p>
 * Layout version, schema package, technical note and environment are
 * deliberately distinct concepts and are never treated as synonyms:
 * {@code layoutVersion} is the official layout version (e.g. "4.00") and
 * {@code schemaPackage} is the bundled revision of the XSD set
 * (e.g. "PL_010f"). Environment (production/homologation) is orthogonal and
 * remains a request-level concern.
 */
public record LayoutProfile(
        String id,
        DocumentType documentType,
        DocumentProvider provider,
        String layoutVersion,
        String schemaPackage,
        LayoutProfileStatus status,
        boolean defaultProfile) {

    public LayoutProfile {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        if (layoutVersion == null || layoutVersion.isBlank()) {
            throw new IllegalArgumentException("layoutVersion must not be blank");
        }
        if (schemaPackage == null || schemaPackage.isBlank()) {
            throw new IllegalArgumentException("schemaPackage must not be blank");
        }
    }
}

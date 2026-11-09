package com.example.nfe.domain.layout;

/**
 * Fiscal document types supported by the platform.
 * <p>
 * Only {@link #NFE} has a functional implementation today. {@link #NFSE}
 * exists so the catalog can model the platform's future surface without
 * announcing functionality that does not exist.
 */
public enum DocumentType {
    NFE,
    NFSE
}

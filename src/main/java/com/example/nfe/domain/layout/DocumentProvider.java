package com.example.nfe.domain.layout;

/**
 * Authorities/providers that operate a fiscal document model.
 * <p>
 * Only {@link #SEFAZ} is implemented. {@link #NATIONAL} is the declared
 * future provider for NFS-e (National NFS-e System). {@link #MUNICIPAL} only
 * prepares the enumeration — no municipal integration exists or is planned
 * in this increment.
 */
public enum DocumentProvider {
    SEFAZ,
    NATIONAL,
    MUNICIPAL
}

package com.example.nfe.domain.layout;

/**
 * Lifecycle status of a {@link LayoutProfile}.
 */
public enum LayoutProfileStatus {
    /** Selectable by explicit selection and by AUTO/default resolution. */
    ACTIVE,
    /**
     * Kept for existing callers; selectable only when explicitly requested
     * and the catalog policy allows explicit deprecated selection.
     */
    DEPRECATED,
    /** Registered but never selectable. */
    DISABLED
}

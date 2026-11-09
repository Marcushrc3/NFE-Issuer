package com.example.nfe.domain.layout;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Immutable in-code catalog of supported layout profiles.
 * <p>
 * The catalog enforces its invariants at construction time:
 * <ul>
 *   <li>document slots are unique;</li>
 *   <li>profile ids are unique;</li>
 *   <li>every profile belongs to a declared document slot;</li>
 *   <li>at most one default profile per (document type, provider);</li>
 *   <li>a default profile must be ACTIVE.</li>
 * </ul>
 * There is no database-backed dynamic update in this increment: the catalog
 * is configured in code, and evolving it requires no change to the domain
 * types — only to the {@link #standard()} factory or new factories.
 */
public final class LayoutProfileCatalog {

    private final List<DocumentSlot> documents;
    private final List<LayoutProfile> profiles;
    private final boolean allowDeprecatedExplicitSelection;

    /**
     * The production catalog: the implemented NF-e profile plus the declared
     * (empty) NFS-e/National slot. Municipal providers are deliberately not
     * declared — no municipal integration exists or is planned.
     */
    public static LayoutProfileCatalog standard() {
        return new LayoutProfileCatalog(
                List.of(
                        new DocumentSlot(DocumentType.NFE, DocumentProvider.SEFAZ),
                        new DocumentSlot(DocumentType.NFSE, DocumentProvider.NATIONAL)),
                List.of(new LayoutProfile(
                        "NFE_4_00_PL_010F",
                        DocumentType.NFE,
                        DocumentProvider.SEFAZ,
                        "4.00",
                        "PL_010f",
                        LayoutProfileStatus.ACTIVE,
                        true)),
                true);
    }

    public LayoutProfileCatalog(List<DocumentSlot> documents,
                                List<LayoutProfile> profiles,
                                boolean allowDeprecatedExplicitSelection) {
        this.documents = List.copyOf(validateDocuments(documents));
        this.profiles = List.copyOf(validateProfiles(this.documents, profiles));
        this.allowDeprecatedExplicitSelection = allowDeprecatedExplicitSelection;
    }

    private static List<DocumentSlot> validateDocuments(List<DocumentSlot> documents) {
        if (documents == null) {
            throw new IllegalArgumentException("documents must not be null");
        }
        Set<DocumentSlot> distinct = new HashSet<>();
        for (DocumentSlot slot : documents) {
            if (slot == null) {
                throw new IllegalArgumentException("documents must not contain null");
            }
            if (!distinct.add(slot)) {
                throw new IllegalArgumentException(
                        "Duplicate document slot: " + slot.documentType() + "/" + slot.provider());
            }
        }
        return documents;
    }

    private static List<LayoutProfile> validateProfiles(List<DocumentSlot> documents,
                                                        List<LayoutProfile> profiles) {
        if (profiles == null) {
            throw new IllegalArgumentException("profiles must not be null");
        }
        Set<String> ids = new HashSet<>();
        Map<DocumentSlot, LayoutProfile> defaults = new HashMap<>();
        for (LayoutProfile profile : profiles) {
            if (profile == null) {
                throw new IllegalArgumentException("profiles must not contain null");
            }
            if (!ids.add(profile.id())) {
                throw new IllegalArgumentException("Duplicate layout profile id: " + profile.id());
            }
            DocumentSlot slot = new DocumentSlot(profile.documentType(), profile.provider());
            if (!documents.contains(slot)) {
                throw new IllegalArgumentException(
                        "Layout profile '" + profile.id() + "' belongs to undeclared document slot "
                                + slot.documentType() + "/" + slot.provider());
            }
            if (profile.defaultProfile()) {
                if (defaults.putIfAbsent(slot, profile) != null) {
                    throw new IllegalArgumentException(
                            "Multiple default layout profiles for " + slot.documentType()
                                    + "/" + slot.provider());
                }
                if (profile.status() != LayoutProfileStatus.ACTIVE) {
                    throw new IllegalArgumentException(
                            "Default layout profile '" + profile.id() + "' must be ACTIVE");
                }
            }
        }
        return profiles;
    }

    /** Declared (document type, provider) slots, in catalog order. */
    public List<DocumentSlot> documents() {
        return documents;
    }

    /** Registered profiles, in catalog order. */
    public List<LayoutProfile> profiles() {
        return profiles;
    }

    /**
     * Whether explicitly requesting a DEPRECATED profile is allowed. The
     * policy is owned by the catalog so it can be tightened per environment
     * without touching the resolver or the domain types.
     */
    public boolean allowDeprecatedExplicitSelection() {
        return allowDeprecatedExplicitSelection;
    }

    public Optional<LayoutProfile> findById(String id) {
        return profiles.stream().filter(profile -> profile.id().equals(id)).findFirst();
    }

    /** The default profile for a slot, if one exists. */
    public Optional<LayoutProfile> defaultProfile(DocumentType documentType, DocumentProvider provider) {
        return profiles.stream()
                .filter(profile -> profile.documentType() == documentType
                        && profile.provider() == provider
                        && profile.defaultProfile())
                .findFirst();
    }
}

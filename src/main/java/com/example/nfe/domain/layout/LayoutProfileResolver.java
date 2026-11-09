package com.example.nfe.domain.layout;

/**
 * Deterministic selection rules over a {@link LayoutProfileCatalog}:
 * <ol>
 *   <li>An explicit profile id resolves exactly that profile.</li>
 *   <li>{@link #AUTO_SELECTION}, blank or omitted resolves the default
 *       active profile for the requested document type and provider.</li>
 *   <li>DISABLED profiles are never selectable.</li>
 *   <li>DEPRECATED profiles remain selectable only when explicitly
 *       requested and the catalog policy allows it.</li>
 *   <li>Profiles of a different document type or provider are never
 *       selected for the requested slot.</li>
 *   <li>When no compatible profile exists, resolution fails with a clear
 *       {@link LayoutProfileResolutionException}.</li>
 * </ol>
 * The resolver is a plain domain component: no Spring, no reflection, no
 * service locator and no dynamic registry.
 */
public final class LayoutProfileResolver {

    /** Explicit selector meaning "pick the default active profile". */
    public static final String AUTO_SELECTION = "AUTO";

    public LayoutProfile resolve(LayoutProfileCatalog catalog,
                                 String requestedProfileId,
                                 DocumentType documentType,
                                 DocumentProvider provider) {
        if (catalog == null) {
            throw new IllegalArgumentException("catalog must not be null");
        }
        if (documentType == null || provider == null) {
            throw new IllegalArgumentException("documentType and provider must not be null");
        }

        if (requestedProfileId == null
                || requestedProfileId.isBlank()
                || AUTO_SELECTION.equals(requestedProfileId.trim())) {
            return catalog.defaultProfile(documentType, provider)
                    .orElseThrow(() -> new LayoutProfileResolutionException(
                            "No default layout profile available for " + documentType + "/" + provider));
        }

        String profileId = requestedProfileId.trim();
        LayoutProfile profile = catalog.findById(profileId)
                .orElseThrow(() -> new LayoutProfileResolutionException(
                        "Unknown layout profile '" + profileId + "'"));

        if (profile.status() == LayoutProfileStatus.DISABLED) {
            throw new LayoutProfileResolutionException(
                    "Layout profile '" + profile.id() + "' is DISABLED and cannot be selected");
        }
        if (profile.status() == LayoutProfileStatus.DEPRECATED
                && !catalog.allowDeprecatedExplicitSelection()) {
            throw new LayoutProfileResolutionException(
                    "Layout profile '" + profile.id() + "' is DEPRECATED and the catalog policy "
                            + "does not allow explicit selection of deprecated profiles");
        }
        if (profile.documentType() != documentType || profile.provider() != provider) {
            throw new LayoutProfileResolutionException(
                    "Layout profile '" + profile.id() + "' is not compatible with "
                            + documentType + "/" + provider);
        }
        return profile;
    }
}

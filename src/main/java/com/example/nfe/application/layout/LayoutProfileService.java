package com.example.nfe.application.layout;

import com.example.nfe.api.dto.DocumentLayoutDto;
import com.example.nfe.api.dto.DocumentLayoutsResponse;
import com.example.nfe.api.dto.LayoutProfileDto;
import com.example.nfe.domain.layout.DocumentProvider;
import com.example.nfe.domain.layout.DocumentSlot;
import com.example.nfe.domain.layout.DocumentType;
import com.example.nfe.domain.layout.LayoutProfile;
import com.example.nfe.domain.layout.LayoutProfileCatalog;
import com.example.nfe.domain.layout.LayoutProfileResolver;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Application entry point for the layout catalog: deterministic profile
 * selection for the implemented NF-e flow, and the catalog view exposed by
 * the REST endpoint.
 */
@Service
public class LayoutProfileService {

    private final LayoutProfileCatalog catalog = LayoutProfileCatalog.standard();
    private final LayoutProfileResolver resolver = new LayoutProfileResolver();

    /**
     * Resolves the layout profile for an NF-e emission request.
     * <p>
     * {@code null}, blank or {@code AUTO} selects the default active profile
     * (currently {@code NFE_4_00_PL_010F}); any other value must name an
     * existing NF-e/SEFAZ profile. Resolution is deterministic: identical
     * inputs always produce the same profile.
     *
     * @param requestedProfileId explicit profile id, {@code AUTO}, blank or null
     * @return the resolved profile
     */
    public LayoutProfile resolveForNfe(String requestedProfileId) {
        return resolver.resolve(catalog, requestedProfileId, DocumentType.NFE, DocumentProvider.SEFAZ);
    }

    /**
     * Catalog view for the API: document slots and their implemented
     * profiles. Declared slots without profiles (NFS-e/National) are listed
     * with an empty profile list — the endpoint never announces profiles
     * that do not have a functional implementation.
     */
    public DocumentLayoutsResponse listSupportedLayouts() {
        List<DocumentLayoutDto> documents = catalog.documents().stream()
                .map(slot -> new DocumentLayoutDto(
                        slot.documentType().name(),
                        slot.provider().name(),
                        profilesOf(slot).stream().map(LayoutProfileService::toDto).toList()))
                .toList();
        return new DocumentLayoutsResponse(documents);
    }

    private List<LayoutProfile> profilesOf(DocumentSlot slot) {
        return catalog.profiles().stream()
                .filter(profile -> profile.documentType() == slot.documentType()
                        && profile.provider() == slot.provider())
                .toList();
    }

    private static LayoutProfileDto toDto(LayoutProfile profile) {
        return new LayoutProfileDto(
                profile.id(),
                profile.layoutVersion(),
                profile.status().name(),
                profile.defaultProfile());
    }
}

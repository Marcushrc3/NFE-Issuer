package com.example.nfe.application.document;

/**
 * Document-level XML validation boundary.
 * <p>
 * Callers state which boundary they mean — no boolean flags. The NF-e
 * implementation is the existing {@code NfeXmlValidator} with its official
 * PL_010f bundled schemas. A future document will bring its own validator
 * and its own schema package.
 */
public interface DocumentXmlValidator {

    /**
     * Validates the unsigned payload of a generated document against the
     * document's official schemas.
     *
     * @param xml the generated XML content
     */
    void validateUnsignedPayload(String xml);

    /**
     * Validates the complete signed document against the document's official
     * schemas.
     *
     * @param xml the signed XML content
     */
    void validateSignedDocument(String xml);
}

package com.example.nfe.application.document;

import com.example.nfe.domain.NfeEmission;

/**
 * Document-level XML generation boundary.
 * <p>
 * Each implemented fiscal document will expose its own generator/validator
 * pair. The NF-e implementation is the existing JAXB generator, wired
 * explicitly against the registered NF-e layout profile — no generic
 * factory, no reflection and no service locator. A future NFS-e will bring
 * its own generator typed to its own domain aggregate.
 */
public interface DocumentXmlGenerator {

    /**
     * Generates the unsigned XML document for the aggregate.
     *
     * @param emission the NF-e domain aggregate
     * @return the generated XML content
     */
    String generate(NfeEmission emission);
}

package com.example.nfe.domain.layout;

/**
 * Thrown when no layout profile can be selected for a request: unknown id,
 * disabled profile, incompatible document/provider combination, deprecated
 * profile blocked by catalog policy, or no default profile for the
 * requested slot.
 */
public class LayoutProfileResolutionException extends RuntimeException {

    public LayoutProfileResolutionException(String message) {
        super(message);
    }
}

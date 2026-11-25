package com.egroup.creawmerl.pillars.wee.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Where a grant award stands, stored in {@code wee_grant_awards.grant_lifecycle_status}. An award starts
 * {@code ACTIVE}; further states come with the routes that set them.
 */
@Getter
@RequiredArgsConstructor
public enum GrantLifecycleStatus {
    ACTIVE("Active");

    /** The name shown in {@code /references}. */
    private final String label;
}

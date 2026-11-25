package com.stride.onboarding.merchant.repository;

/** Projection: how many non-deleted documents one merchant has. */
public interface OrganisationDocumentCount {

    Long getOrganisationId();

    long getDocumentCount();
}

package com.stride.identity.platform.organisation;

/** Projection: how many live rows of something one organisation has. */
public interface OrganisationCount {

    Long getOrganisationId();

    long getTotal();
}

package com.stride.onboarding.merchant.service;

import com.stride.onboarding.merchant.model.KycCheck;
import com.stride.onboarding.merchant.model.KycDocument;
import com.stride.onboarding.merchant.model.OrganisationPerson;
import java.util.List;

/**
 * Everything KYB looks at for one merchant: its linked people, the documents of the merchant and
 * of those people, and every check on any of them (newest first).
 */
public record KybRecords(List<OrganisationPerson> personLinks, List<KycDocument> documents, List<KycCheck> checks) {
}

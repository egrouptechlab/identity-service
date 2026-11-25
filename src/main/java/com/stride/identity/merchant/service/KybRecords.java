package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.KycCheck;
import com.stride.identity.merchant.model.KycDocument;
import com.stride.identity.platform.organisation.OrganisationPerson;
import java.util.List;

/**
 * Everything KYB looks at for one merchant: its linked people, the documents of the merchant and
 * of those people, and every check on any of them (newest first).
 */
public record KybRecords(List<OrganisationPerson> personLinks, List<KycDocument> documents, List<KycCheck> checks) {
}

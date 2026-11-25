package com.stride.onboarding.merchant.repository;

import com.stride.onboarding.merchant.model.KycDocument;
import com.stride.onboarding.merchant.model.MerchantCodes;
import com.stride.onboarding.merchant.model.Organisation;
import com.stride.onboarding.merchant.model.OrganisationPerson;
import com.stride.onboarding.merchant.model.OrganisationProduct;
import com.stride.onboarding.shared.model.StatusCodes;
import jakarta.persistence.criteria.Subquery;
import java.time.Instant;
import lombok.experimental.UtilityClass;
import org.springframework.data.jpa.domain.Specification;

/**
 * Optional `GET /merchants` filters, composed with {@link org.springframework.data.jpa.repository.JpaSpecificationExecutor}
 * so a missing filter adds no predicate at all (`references/sql-templates.md`'s paged-list shape).
 * `stage` is approximated at the SQL level from its two local inputs (KYB status, whether any
 * document exists) — the third input (a feature live in its own service) isn't knowable here yet,
 * so every non-{@code PENDING} merchant currently matches {@code CONFIGURING} and nothing ever
 * matches {@code LIVE}; this stays consistent with what {@code MerchantStatusCalculator} computes
 * per row today, and corrects itself once ONB-07/08 supply that signal.
 */
@UtilityClass
public class OrganisationSpecifications {

    public Specification<Organisation> notDeleted() {
        return (root, query, cb) -> cb.isFalse(root.get("deleted"));
    }

    public Specification<Organisation> countryCode(final String countryCode) {
        return (root, query, cb) -> cb.equal(root.get("country").get("countryCode"), countryCode);
    }

    public Specification<Organisation> search(final String text) {
        return (root, query, cb) -> {
            String pattern = "%" + text.toLowerCase() + "%";
            return cb.or(
                    cb.like(cb.lower(root.get("legalName")), pattern),
                    cb.like(cb.lower(root.get("tradingName")), pattern),
                    cb.like(cb.lower(root.get("registrationNumber")), pattern));
        };
    }

    public Specification<Organisation> createdFrom(final Instant from) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), from);
    }

    public Specification<Organisation> createdBefore(final Instant to) {
        return (root, query, cb) -> cb.lessThan(root.get("createdAt"), to);
    }

    /** The merchant's `psp`/`MERCHANT` KYB row has this exact status. */
    public Specification<Organisation> kybStatus(final String kybStatus) {
        return (root, query, cb) -> cb.exists(kybSubquery(root, query, cb, kybStatus));
    }

    /** `CAPTURED`: KYB `PENDING`, no document. `KYB_IN_REVIEW`: KYB `PENDING`, at least one document. */
    public Specification<Organisation> stageCaptured() {
        return (root, query, cb) -> cb.and(cb.exists(kybSubquery(root, query, cb, StatusCodes.PENDING)), cb.not(cb.exists(documentSubquery(root, query, cb))));
    }

    public Specification<Organisation> stageKybInReview() {
        return (root, query, cb) -> cb.and(cb.exists(kybSubquery(root, query, cb, StatusCodes.PENDING)), cb.exists(documentSubquery(root, query, cb)));
    }

    /** `CONFIGURING`: KYB decided, not `PENDING`. Stands in for `LIVE` too until ONB-07/08 exist (see class javadoc). */
    public Specification<Organisation> stageConfiguring() {
        return (root, query, cb) -> cb.not(cb.exists(kybSubquery(root, query, cb, StatusCodes.PENDING)));
    }

    /** No merchant can be `LIVE` without a feature live in its own service — unknowable here yet. */
    public Specification<Organisation> stageLive() {
        return (root, query, cb) -> cb.disjunction();
    }

    private Subquery<Long> kybSubquery(final jakarta.persistence.criteria.Root<Organisation> root, final jakarta.persistence.criteria.CriteriaQuery<?> query,
                                        final jakarta.persistence.criteria.CriteriaBuilder cb, final String kybStatus) {
        Subquery<Long> subquery = query.subquery(Long.class);
        var op = subquery.from(OrganisationProduct.class);
        var product = op.join("product");
        subquery.select(op.get("id"));
        subquery.where(cb.and(
                cb.equal(op.get("organisationId"), root.get("id")),
                cb.equal(product.get("code"), MerchantCodes.PSP_PRODUCT),
                cb.equal(op.get("productRole"), MerchantCodes.MERCHANT_ROLE),
                cb.equal(op.get("status"), kybStatus),
                cb.isFalse(op.get("deleted"))));
        return subquery;
    }

    private Subquery<Long> documentSubquery(final jakarta.persistence.criteria.Root<Organisation> root, final jakarta.persistence.criteria.CriteriaQuery<?> query,
                                             final jakarta.persistence.criteria.CriteriaBuilder cb) {
        Subquery<Long> subquery = query.subquery(Long.class);
        var kyc = subquery.from(KycDocument.class);
        Subquery<Long> personLink = subquery.subquery(Long.class);
        var link = personLink.from(OrganisationPerson.class);
        personLink.select(link.get("id"));
        personLink.where(cb.and(cb.equal(link.get("organisationId"), root.get("id")),
                cb.equal(link.get("person").get("id"), kyc.get("personId")), cb.isFalse(link.get("deleted"))));
        subquery.select(kyc.get("id"));
        subquery.where(cb.and(cb.or(cb.equal(kyc.get("organisationId"), root.get("id")), cb.exists(personLink)),
                cb.isFalse(kyc.get("deleted"))));
        return subquery;
    }
}

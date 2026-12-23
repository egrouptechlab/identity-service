package com.stride.identity.merchant.repository;

import com.stride.identity.shared.dto.ListFilter;
import com.stride.identity.shared.util.StatusFilters;
import com.stride.identity.platform.reference.OrganisationProductStatus;
import com.stride.identity.platform.reference.OrganisationStatus;
import com.stride.identity.merchant.model.KycDocument;
import com.stride.identity.merchant.model.MerchantCodes;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationPerson;
import com.stride.identity.platform.organisation.OrganisationProduct;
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

    public static Specification<Organisation> notDeleted() {
        return (root, query, cb) -> cb.isFalse(root.get("deleted"));
    }

    public static Specification<Organisation> countryCode(String countryCode) {
        return (root, query, cb) -> cb.equal(root.get("country").get("countryCode"), countryCode);
    }

    /**
     * Trading name or registration number starts with {@code pattern} (already {@code term%} with
     * wildcards escaped). No {@code lower()}: the collation ignores case and the indexes stay usable.
     */
    public static Specification<Organisation> startsWith(String pattern) {
        return (root, query, cb) -> cb.or(
                cb.like(root.get("tradingName"), pattern, ListFilter.LIKE_ESCAPE),
                cb.like(root.get("registrationNumber"), pattern, ListFilter.LIKE_ESCAPE));
    }

    /** An unknown status matches no merchant. */
    public static Specification<Organisation> status(String status) {
        return (root, query, cb) -> StatusFilters.statusEquals(cb, root.get("status"), OrganisationStatus.class, status);
    }

    /** The merchant has a live row for this feature's product, whatever its status. */
    public static Specification<Organisation> hasFeature(com.stride.identity.merchant.model.MerchantFeature feature) {
        return (root, query, cb) -> {
            Subquery<Long> subquery = query.subquery(Long.class);
            var op = subquery.from(OrganisationProduct.class);
            subquery.select(op.get("id"));
            subquery.where(cb.and(
                    cb.equal(op.get("organisationId"), root.get("id")),
                    cb.equal(op.join("product").get("code"), feature.productCode()),
                    cb.isFalse(op.get("deleted"))));
            return cb.exists(subquery);
        };
    }

    public static Specification<Organisation> createdFrom(Instant from) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), from);
    }

    public static Specification<Organisation> createdBefore(Instant to) {
        return (root, query, cb) -> cb.lessThan(root.get("createdAt"), to);
    }

    /** The merchant's `psp`/`MERCHANT` KYB row has this exact status. */
    public static Specification<Organisation> kybStatus(String kybStatus) {
        return (root, query, cb) -> {
            OrganisationProductStatus wanted = parseKybStatus(kybStatus);
            return wanted == null ? cb.disjunction() : cb.exists(kybSubquery(root, query, cb, wanted));
        };
    }

    /** `CAPTURED`: KYB `PENDING`, no document. `KYB_IN_REVIEW`: KYB `PENDING`, at least one document. */
    public static Specification<Organisation> stageCaptured() {
        return (root, query, cb) -> cb.and(cb.exists(kybSubquery(root, query, cb, OrganisationProductStatus.PENDING)), cb.not(cb.exists(documentSubquery(root, query, cb))));
    }

    public static Specification<Organisation> stageKybInReview() {
        return (root, query, cb) -> cb.and(cb.exists(kybSubquery(root, query, cb, OrganisationProductStatus.PENDING)), cb.exists(documentSubquery(root, query, cb)));
    }

    /** `CONFIGURING`: KYB decided, not `PENDING`. Stands in for `LIVE` too until ONB-07/08 exist (see class javadoc). */
    public static Specification<Organisation> stageConfiguring() {
        return (root, query, cb) -> cb.not(cb.exists(kybSubquery(root, query, cb, OrganisationProductStatus.PENDING)));
    }

    /** No merchant can be `LIVE` without a feature live in its own service — unknowable here yet. */
    public static Specification<Organisation> stageLive() {
        return (root, query, cb) -> cb.disjunction();
    }

    private static Subquery<Long> kybSubquery(jakarta.persistence.criteria.Root<Organisation> root, jakarta.persistence.criteria.CriteriaQuery<?> query,
            jakarta.persistence.criteria.CriteriaBuilder cb, OrganisationProductStatus kybStatus) {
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

    /** {@code null} when the filter names no KYB status, so it matches no merchant. */
    private static OrganisationProductStatus parseKybStatus(String value) {
        for (OrganisationProductStatus status : OrganisationProductStatus.values()) {
            if (status.name().equals(value.trim())) return status;
        }
        return null;
    }

    private static Subquery<Long> documentSubquery(jakarta.persistence.criteria.Root<Organisation> root, jakarta.persistence.criteria.CriteriaQuery<?> query,
            jakarta.persistence.criteria.CriteriaBuilder cb) {
        Subquery<Long> subquery = query.subquery(Long.class);
        var kyc = subquery.from(KycDocument.class);
        Subquery<Long> personLink = subquery.subquery(Long.class);
        var link = personLink.from(OrganisationPerson.class);
        personLink.select(link.get("id"));
        personLink.where(cb.and(cb.equal(link.get("organisationId"), root.get("id")),
                cb.equal(link.get("person").get("id"), kyc.get("personId")), cb.isFalse(link.get("deleted"))));
        subquery.select(kyc.get("id"));
        subquery.where(cb.and(cb.or(cb.equal(kyc.get("organisationId"), root.get("id")), cb.exists(personLink)), cb.isFalse(kyc.get("deleted"))));
        return subquery;
    }
}

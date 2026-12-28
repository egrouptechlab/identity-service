package com.stride.identity.merchant.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.merchant.model.KybSubjectType;
import com.stride.identity.merchant.model.MerchantFeature;
import com.stride.identity.platform.accesscontrol.RoleCatalogueResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The former records keep their JSON field names now that they are builder classes. */
@DisplayName("Response classes converted from records keep their JSON shape")
class ResponseJsonShapeTest {

    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    private JsonNode json(Object value) {
        return mapper.valueToTree(value);
    }

    @Test
    void profileParts() {
        assertThat(fields(json(MerchantProfileResponse.Actor.builder().id(1L).name("Ann").at(Instant.EPOCH).build())))
                .containsExactlyInAnyOrder("id", "name", "at");
        assertThat(fields(json(MerchantProfileResponse.Address.builder().addressType("REGISTERED").build())))
                .containsExactlyInAnyOrder("addressType", "addressLine1", "addressLine2", "city", "region", "postalCode", "countryCode");
        assertThat(fields(json(MerchantProfileResponse.Check.builder().id(1L).subjectType(KybSubjectType.PERSON).build())))
                .containsExactlyInAnyOrder("id", "subjectType", "subjectId", "subjectName", "provider", "result", "note", "checkedBy", "createdAt");
    }

    @Test
    void featureAlwaysSendsStatusDescriptionAndOmitsUnsetSynced() {
        JsonNode summary = json(MerchantFeatureResponse.builder().feature(MerchantFeature.COLLECTION).status("ACTIVE").build());

        assertThat(fields(summary)).containsExactlyInAnyOrder("feature", "status", "statusDescription");
        assertThat(summary.get("statusDescription").isNull()).isTrue();
        assertThat(summary.get("feature").asText()).isEqualTo("COLLECTION");
    }

    @Test
    void listResponsesAndRoleCatalogue() {
        assertThat(fields(json(MerchantUserListResponse.builder().items(List.of()).totals(Map.of()).roles(List.of()).build())))
                .containsExactlyInAnyOrder("items", "page", "pageSize", "totalItems", "totalPages", "totals", "roles");
        assertThat(fields(json(ApiClientListResponse.builder().items(List.of()).totals(Map.of()).roles(List.of()).build())))
                .containsExactlyInAnyOrder("items", "page", "pageSize", "totalItems", "totalPages", "totals", "roles");
        assertThat(fields(json(RoleCatalogueResponse.builder().code("STAFF_ADMIN").permissions(List.of()).build())))
                .containsExactlyInAnyOrder("code", "name", "description", "audience", "permissions", "locked", "updatedAt");
    }

    private static List<String> fields(JsonNode node) {
        List<String> names = new ArrayList<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }
}

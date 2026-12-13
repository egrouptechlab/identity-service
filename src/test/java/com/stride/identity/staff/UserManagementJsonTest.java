package com.stride.identity.staff;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.stride.identity.merchant.dto.MerchantUserResponse;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class UserManagementJsonTest {
    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void merchantUserListUsesCreationMetadataWithoutAnInvitation() {
        MerchantUserResponse row = MerchantUserResponse.builder().id(1L).userAccountId(2L).personId(3L)
                .firstName("Ann").lastName("Otieno").status("ACTIVE").accountStatus("ACTIVE")
                .locked(true).passwordChangeRequired(false).owner(false).roles(List.of("MERCHANT_ADMIN"))
                .createdAt(Instant.parse("2026-12-12T08:00:00Z"))
                .updatedAt(Instant.parse("2026-12-12T08:00:00Z")).build();

        var body = json.valueToTree(row);

        assertThat(body.get("createdBy").isNull()).isTrue();
        assertThat(body.get("locked").asBoolean()).isTrue();
        assertThat(body.get("updatedAt")).isNotNull();
    }

    @Test
    void staffChannelAccessUsesTheDashboardFieldNames() {
        StaffResponse row = StaffResponse.builder()
                .id(1L)
                .username("ann")
                .firstName("Ann")
                .lastName("Otieno")
                .status("ACTIVE")
                .roles(List.of())
                .channelAccess(List.of(new StaffResponse.Channel("BACK_OFFICE", "ACTIVE", null)))
                .createdAt(Instant.parse("2026-12-12T08:00:00Z"))
                .updatedAt(Instant.parse("2026-12-12T08:00:00Z"))
                .build();

        var body = json.valueToTree(row);

        assertThat(body.get("phoneNumberMasked").isNull()).isTrue();
        assertThat(body.get("channelAccess").get(0).get("status").asText()).isEqualTo("ACTIVE");
    }
}

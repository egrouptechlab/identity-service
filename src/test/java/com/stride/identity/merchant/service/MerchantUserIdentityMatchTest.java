package com.stride.identity.merchant.service;

import com.stride.identity.merchant.dto.MerchantUserCreateRequest;
import com.stride.identity.merchant.mapper.MerchantUserMapper;
import com.stride.identity.platform.account.AccountSessionControl;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.accesscontrol.RoleRepository;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.organisation.OrganisationPersonRepository;
import com.stride.identity.platform.organisation.OrganisationUserRepository;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.shared.exception.ValidationException;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class MerchantUserIdentityMatchTest {
    @Test
    void refusesToReuseAnotherPersonsPhoneWithDifferentEmail() {
        PersonRepository people = mock(PersonRepository.class);
        RoleRepository roles = mock(RoleRepository.class);
        when(roles.findByCodeInAndDeletedFalse(List.of("MERCHANT_VIEWER"))).thenReturn(List.of(mock(Role.class)));
        Person existing = new Person();
        existing.setId(99L);
        existing.setEmail("existing@example.com");
        when(people.findFirstByPhoneNumberAndDeletedFalse("254700000000")).thenReturn(Optional.of(existing));
        var service = new MerchantUserService(mock(MerchantLookup.class), people,
                new com.stride.identity.platform.person.PersonService(people, new com.stride.identity.platform.person.PersonMapper()),
                mock(UserAccountRepository.class), mock(OrganisationUserRepository.class), mock(OrganisationPersonRepository.class), roles, mock(RoleAssignmentRepository.class),
                mock(org.springframework.security.crypto.password.PasswordEncoder.class), mock(MerchantUserCredentialsNotifier.class), mock(AuditWriter.class), Clock.systemUTC(),
                mock(AccountSessionControl.class), new MerchantUserMapper(), mock(com.stride.identity.platform.account.AccountLockoutReader.class),
                mock(com.stride.identity.platform.audit.AuditCreations.class), mock(com.stride.identity.platform.account.AccountDirectory.class),
                mock(com.stride.identity.platform.account.UserChannelAccessRepository.class));
        var request = MerchantUserCreateRequest.builder().firstName("Other").lastName("User").email("other@example.com").phoneNumber("254700000000")
                .roles(List.of("MERCHANT_VIEWER")).build();

        assertThatThrownBy(() -> service.create(12L, request, null))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Phone number belongs to another person");
        verify(people, never()).saveAndFlush(any());
    }
}

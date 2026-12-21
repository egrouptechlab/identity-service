package com.stride.identity.user.service;

import com.stride.identity.platform.accesscontrol.Role;
import com.stride.identity.platform.accesscontrol.RoleAssignment;
import com.stride.identity.platform.accesscontrol.RoleAssignmentRepository;
import com.stride.identity.platform.account.AccountDirectory;
import com.stride.identity.platform.account.AccountLockoutReader;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserChannelAccess;
import com.stride.identity.platform.account.UserChannelAccessRepository;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditCreations;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditLog;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.util.ContactMasker;
import com.stride.identity.user.dto.UserResponse;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Builds the user responses from accounts and what belongs to them. People, global roles, channel
 * access and creators are loaded once for a whole page; lockout state is read per account.
 */
@Component
@RequiredArgsConstructor
public class UserResponseAssembler {
    private final PersonRepository personRepository;
    private final RoleAssignmentRepository roleAssignmentRepository;
    private final UserChannelAccessRepository userChannelAccessRepository;
    private final AccountLockoutReader accountLockoutReader;
    private final AuditCreations auditCreations;
    private final AccountDirectory accountDirectory;

    public UserResponse toResponse(UserAccount account) {
        return toResponses(List.of(account)).getFirst();
    }

    /** Responses for a page of accounts in a fixed number of queries, plus one lockout read per account. */
    public List<UserResponse> toResponses(List<UserAccount> page) {
        if (page.isEmpty()) {
            return List.of();
        }
        List<Long> ids = page.stream().map(UserAccount::getId).toList();
        Map<Long, Person> persons = personRepository.findAllById(page.stream().map(UserAccount::getPersonId).distinct().toList()).stream()
                .filter(person -> !person.isDeleted())
                .collect(Collectors.toMap(Person::getId, Function.identity()));
        Map<Long, List<RoleAssignment>> rolesByAccount = groupByAccount(
                roleAssignmentRepository.findActiveGlobalByUserAccountIdIn(ids),
                RoleAssignment::getUserAccountId);
        Map<Long, List<UserChannelAccess>> channelsByAccount = groupByAccount(userChannelAccessRepository.findByUserAccountIdIn(ids),
                UserChannelAccess::getUserAccountId);
        Map<Long, UserResponse.Actor> creatorsByAccount = creatorsByAccount(ids);
        return page.stream().map(account -> {
            Person person = persons.get(account.getPersonId());
            if (person == null) {
                throw new NotFoundException("Person not found.");
            }
            return toResponse(account, person, rolesByAccount.getOrDefault(account.getId(), List.of()),
                    channelsByAccount.getOrDefault(account.getId(), List.of()), creatorsByAccount.get(account.getId()));
        }).toList();
    }

    private UserResponse toResponse(UserAccount account, Person person, List<RoleAssignment> active,
            List<UserChannelAccess> access, UserResponse.Actor createdBy) {
        return UserResponse.builder()
                .id(account.getId())
                .username(account.getUsername())
                .firstName(person.getFirstName())
                .middleName(person.getMiddleName())
                .lastName(person.getLastName())
                .email(person.getEmail())
                .phoneNumberMasked(ContactMasker.maskPhone(person.getPhoneNumber()))
                .status(account.getStatus())
                .statusDescription(account.getStatusDescription())
                .locked(accountLockoutReader.isLocked(account.getId()))
                .passwordChangeRequired(account.isPasswordChangeRequired())
                .roles(active.stream().map(row -> new UserResponse.Role(row.getRole().getCode(), row.getRole().getName())).toList())
                .permissions(permissionCodes(active.stream().map(RoleAssignment::getRole).toList()))
                .channelAccess(access.stream()
                        .map(row -> new UserResponse.Channel(row.getChannel(), row.getStatus(), row.getStatusDescription())).toList())
                .createdBy(createdBy)
                .createdAt(account.getCreatedAt())
                .updatedAt(account.getUpdatedAt())
                .build();
    }

    private static List<String> permissionCodes(Collection<Role> granted) {
        return granted.stream().flatMap(role -> role.permissionCodes().stream())
                .distinct().sorted().toList();
    }

    private static <T> Map<Long, List<T>> groupByAccount(List<T> rows, Function<T, Long> accountId) {
        return rows.stream().collect(Collectors.groupingBy(accountId, LinkedHashMap::new, Collectors.toList()));
    }

    /** Account id -> the administrator who created it, in three queries for the whole page. */
    private Map<Long, UserResponse.Actor> creatorsByAccount(List<Long> accountIds) {
        Map<Long, AuditLog> created = auditCreations.firstByEntity(AuditEntityType.USER_ACCOUNT, accountIds, AuditAction.STAFF_CREATED);
        Map<Long, String> names = accountDirectory.fullNames(created.values().stream().map(AuditLog::getUserAccountId).toList());
        Map<Long, UserResponse.Actor> creators = new HashMap<>();
        created.forEach((accountId, row) -> creators.put(accountId,
                UserResponse.Actor.builder().id(row.getUserAccountId()).name(names.get(row.getUserAccountId()))
                        .at(row.getCreatedAt()).build()));
        return creators;
    }
}

package com.stride.onboarding.merchant.repository;

import com.fasterxml.jackson.databind.JsonNode;
import com.stride.onboarding.auth.model.UserAccount;
import com.stride.onboarding.auth.repository.UserAccountRepository;
import com.stride.onboarding.merchant.dto.AuditActor;
import com.stride.onboarding.merchant.dto.MerchantProfileDto.Actor;
import com.stride.onboarding.merchant.dto.SubjectActor;
import com.stride.onboarding.merchant.model.Person;
import com.stride.onboarding.shared.audit.AuditAction;
import com.stride.onboarding.shared.audit.AuditEntityType;
import com.stride.onboarding.shared.audit.AuditFields;
import com.stride.onboarding.shared.audit.AuditLog;
import com.stride.onboarding.shared.audit.AuditLogRepository;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Resolves audit actors for merchant profiles from JPA audit, user, and person entities. */
@Repository
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MerchantAuditReader {
    private static final List<String> PROFILE_ACTIONS = List.of(
            AuditAction.MERCHANT_CREATED.name(), AuditAction.KYB_APPROVED.name(), AuditAction.KYB_REJECTED.name());
    private static final List<String> SUBJECT_ACTIONS = List.of(
            AuditAction.DOCUMENT_UPLOADED.name(), AuditAction.DOCUMENT_REVIEWED.name(), AuditAction.CHECK_RECORDED.name());

    private final AuditLogRepository auditLogs;
    private final UserAccountRepository users;
    private final PersonRepository people;

    public List<AuditActor> profileActors(long merchantId) {
        List<AuditLog> rows = rowsFor(merchantId, PROFILE_ACTIONS);
        Map<Long, Person> actors = actorPersons(rows);
        return rows.stream().map(row -> new AuditActor(row.getAction(),
                new Actor(row.getUserAccountId(), nameOf(actors.get(row.getUserAccountId())), row.getCreatedAt())))
                .toList();
    }

    public List<SubjectActor> subjectActors(long merchantId) {
        List<AuditLog> rows = rowsFor(merchantId, SUBJECT_ACTIONS);
        Map<Long, Person> actors = actorPersons(rows);
        return rows.stream().map(row -> new SubjectActor(row.getAction(), subjectId(row.getNewValues()),
                nameOf(actors.get(row.getUserAccountId())))).toList();
    }

    private List<AuditLog> rowsFor(long merchantId, List<String> actions) {
        return auditLogs.findByEntityTypeAndEntityIdAndActionInOrderByCreatedAtAscIdAsc(
                AuditEntityType.ORGANISATION, merchantId, actions);
    }

    private Map<Long, Person> actorPersons(List<AuditLog> rows) {
        List<Long> userIds = rows.stream().map(AuditLog::getUserAccountId).filter(java.util.Objects::nonNull).distinct().toList();
        Map<Long, UserAccount> accounts = users.findAllById(userIds).stream()
                .collect(Collectors.toMap(UserAccount::getId, Function.identity()));
        List<Long> personIds = accounts.values().stream().map(UserAccount::getPersonId)
                .filter(java.util.Objects::nonNull).distinct().toList();
        Map<Long, Person> persons = people.findAllById(personIds).stream()
                .collect(Collectors.toMap(Person::getId, Function.identity()));
        return accounts.entrySet().stream().filter(entry -> persons.containsKey(entry.getValue().getPersonId()))
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> persons.get(entry.getValue().getPersonId())));
    }

    private static String nameOf(Person person) {
        return person == null ? null : person.getFirstName() + " " + person.getLastName();
    }

    private static Long subjectId(JsonNode values) {
        if (values == null) return null;
        JsonNode id = values.hasNonNull(AuditFields.DOCUMENT_ID) ? values.get(AuditFields.DOCUMENT_ID) : values.get(AuditFields.CHECK_ID);
        return id == null || id.isNull() ? null : Long.valueOf(id.asText());
    }
}

package com.stride.identity.merchant.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.stride.identity.merchant.dto.MerchantProfileResponse.Actor;
import com.stride.identity.merchant.model.MerchantProfileActors;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditFields;
import com.stride.identity.platform.audit.AuditLog;
import com.stride.identity.platform.audit.AuditLogRepository;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.person.PersonRepository;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Reads who did what on a merchant's profile from its audit rows, naming each actor from their person. */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MerchantAuditReader {
    private static final Set<String> KYB_DECISIONS = Set.of(AuditAction.KYB_APPROVED.name(), AuditAction.KYB_REJECTED.name());
    private static final List<String> ACTIONS = List.of(
            AuditAction.MERCHANT_CREATED.name(), AuditAction.KYB_APPROVED.name(), AuditAction.KYB_REJECTED.name(),
            AuditAction.DOCUMENT_UPLOADED.name(), AuditAction.DOCUMENT_REVIEWED.name(), AuditAction.CHECK_RECORDED.name());

    private final AuditLogRepository auditLogRepository;
    private final UserAccountRepository userAccountRepository;
    private final PersonRepository personRepository;

    /** Who created the merchant, who last decided its KYB, and who last acted on each document and check. */
    public MerchantProfileActors profileActors(long merchantId) {
        List<AuditLog> rows = auditLogRepository.findByEntityTypeAndEntityIdAndActionInOrderByCreatedAtAscIdAsc(
                AuditEntityType.ORGANISATION, merchantId, ACTIONS);
        Map<Long, Person> actors = actorPersons(rows);
        return MerchantProfileActors.builder()
                .createdBy(rows.stream().filter(row -> AuditAction.MERCHANT_CREATED.name().equals(row.getAction()))
                        .map(row -> actor(row, actors)).findFirst().orElse(null))
                .kybDecidedBy(rows.stream().filter(row -> KYB_DECISIONS.contains(row.getAction()))
                        .map(row -> actor(row, actors)).reduce((earlier, later) -> later).orElse(null))
                .uploadedBy(namesBySubject(rows, actors, AuditAction.DOCUMENT_UPLOADED))
                .reviewedBy(namesBySubject(rows, actors, AuditAction.DOCUMENT_REVIEWED))
                .checkedBy(namesBySubject(rows, actors, AuditAction.CHECK_RECORDED))
                .build();
    }

    private static Actor actor(AuditLog row, Map<Long, Person> actors) {
        return Actor.builder().id(row.getUserAccountId()).name(nameOf(actors.get(row.getUserAccountId())))
                .at(row.getCreatedAt()).build();
    }

    /** Subject id -> name of whoever last did {@code action} to it. */
    private static Map<Long, String> namesBySubject(List<AuditLog> rows, Map<Long, Person> actors,
                                                    AuditAction action) {
        return rows.stream()
                .filter(row -> action.name().equals(row.getAction()))
                .filter(row -> subjectId(row.getNewValues()) != null && nameOf(actors.get(row.getUserAccountId())) != null)
                .collect(Collectors.toMap(row -> subjectId(row.getNewValues()), row -> nameOf(actors.get(row.getUserAccountId())),
                        (earlier, later) -> later));
    }

    private Map<Long, Person> actorPersons(List<AuditLog> rows) {
        List<Long> userIds = rows.stream().map(AuditLog::getUserAccountId).filter(Objects::nonNull).distinct().toList();
        Map<Long, UserAccount> accounts = userAccountRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(UserAccount::getId, Function.identity()));
        List<Long> personIds = accounts.values().stream().map(UserAccount::getPersonId)
                .filter(Objects::nonNull).distinct().toList();
        Map<Long, Person> persons = personRepository.findAllById(personIds).stream()
                .collect(Collectors.toMap(Person::getId, Function.identity()));
        return accounts.entrySet().stream().filter(entry -> persons.containsKey(entry.getValue().getPersonId()))
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> persons.get(entry.getValue().getPersonId())));
    }

    private static String nameOf(Person person) {
        return person == null ? null : person.fullName();
    }

    private static Long subjectId(JsonNode values) {
        if (values == null) return null;
        JsonNode id = values.hasNonNull(AuditFields.DOCUMENT_ID) ? values.get(AuditFields.DOCUMENT_ID) : values.get(AuditFields.CHECK_ID);
        return id == null || id.isNull() ? null : Long.valueOf(id.asText());
    }
}

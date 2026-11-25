package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.pillars.vawg.dto.VawgServiceItemDto;
import com.egroup.creawmerl.pillars.vawg.mapper.VawgServiceItemMapper;
import com.egroup.creawmerl.pillars.vawg.model.LegalCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationCase;
import com.egroup.creawmerl.pillars.vawg.repository.CounsellingSessionRepository;
import com.egroup.creawmerl.pillars.vawg.repository.CourtSessionRepository;
import com.egroup.creawmerl.pillars.vawg.repository.LegalCaseRepository;
import com.egroup.creawmerl.pillars.vawg.repository.MediationCaseRepository;
import com.egroup.creawmerl.pillars.vawg.repository.MediationSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * A survivor's recent VAWG services, so they can rate them over the channels: counselling, mediation and court
 * sessions dated on or after {@code since}, and legal cases still open or closed on or after it. Only live rows
 * count. Each item carries no notes, outcomes, case numbers or names ({@link VawgServiceItemMapper}). No
 * permission is checked here: the channel API serves the survivor's own.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VawgServiceHistoryQueryService {

    private final CounsellingSessionRepository counsellingSessionRepository;
    private final MediationCaseRepository mediationCaseRepository;
    private final MediationSessionRepository mediationSessionRepository;
    private final LegalCaseRepository legalCaseRepository;
    private final CourtSessionRepository courtSessionRepository;
    private final VawgServiceItemMapper mapper;

    public List<VawgServiceItemDto> findRecentServices(final Collection<Integer> enrollmentIds, final LocalDate since) {
        if (enrollmentIds.isEmpty()) return List.of();
        List<VawgServiceItemDto> items = new ArrayList<>();
        counsellingSessionRepository.findByEnrollmentIdInAndDeletedFalse(enrollmentIds).stream()
                .filter(session -> session.isActive() && !session.getSessionDate().isBefore(since))
                .map(mapper::toItem)
                .forEach(items::add);
        addMediationSessions(enrollmentIds, since, items);
        addLegalCasesAndCourtSessions(enrollmentIds, since, items);
        return items;
    }

    private void addMediationSessions(final Collection<Integer> enrollmentIds, final LocalDate since, final List<VawgServiceItemDto> items) {
        Map<Integer, MediationCase> cases = mediationCaseRepository.findByEnrollmentIdInAndDeletedFalse(enrollmentIds).stream()
                .filter(MediationCase::isActive)
                .collect(Collectors.toMap(MediationCase::getId, Function.identity()));
        if (cases.isEmpty()) return;
        mediationSessionRepository.findByMediationCaseIdInAndDeletedFalseOrderBySessionNoAsc(cases.keySet()).stream()
                .filter(session -> session.isActive() && !session.getSessionDate().isBefore(since))
                .map(session -> mapper.toItem(session, cases.get(session.getMediationCaseId())))
                .forEach(items::add);
    }

    private void addLegalCasesAndCourtSessions(final Collection<Integer> enrollmentIds, final LocalDate since,
                                               final List<VawgServiceItemDto> items) {
        Map<Integer, LegalCase> cases = legalCaseRepository.findByEnrollmentIdInAndDeletedFalse(enrollmentIds).stream()
                .filter(LegalCase::isActive)
                .collect(Collectors.toMap(LegalCase::getId, Function.identity()));
        if (cases.isEmpty()) return;
        cases.values().stream()
                .filter(legalCase -> legalCase.getClosedDate() == null || !legalCase.getClosedDate().isBefore(since))
                .map(mapper::toItem)
                .forEach(items::add);
        courtSessionRepository.findByLegalCaseIdInAndDeletedFalseOrderBySessionNoAsc(cases.keySet()).stream()
                .filter(session -> session.isActive() && !session.getSessionDate().isBefore(since))
                .map(session -> mapper.toItem(session, cases.get(session.getLegalCaseId())))
                .forEach(items::add);
    }
}

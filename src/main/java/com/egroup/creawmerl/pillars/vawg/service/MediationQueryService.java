package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.vawg.dto.MediationCaseFiltersDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationCaseResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationSessionFiltersDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationSessionResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.RecordNamesDto;
import com.egroup.creawmerl.pillars.vawg.mapper.MediationCaseMapper;
import com.egroup.creawmerl.pillars.vawg.mapper.MediationSessionMapper;
import com.egroup.creawmerl.pillars.vawg.model.MediationCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationSession;
import com.egroup.creawmerl.pillars.vawg.repository.MediationCaseRepository;
import com.egroup.creawmerl.pillars.vawg.repository.MediationSessionRepository;
import com.egroup.creawmerl.shared.util.Includes;
import com.egroup.creawmerl.pillars.vawg.service.RecordNameLookup;
import com.egroup.creawmerl.pillars.vawg.service.VawgAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Reads mediations and their sittings under the global {@code READ} gate. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MediationQueryService {

    /** The related lists one mediation can add with {@code include}. */
    private static final Set<String> CASE_INCLUDES = Set.of("sessions", "documents");

    private final MediationCaseRepository caseRepository;
    private final MediationSessionRepository sessionRepository;
    private final VawgAccess access;
    private final RecordNameLookup nameLookup;
    private final DocumentQueryService documentQueryService;
    private final MediationCaseMapper caseMapper;
    private final MediationSessionMapper sessionMapper;

    /** A page of mediations, filtered by enrolment and status, in id order. */
    public PaginatedResponseDto<MediationCaseResponseDto> listCases(final MediationCaseFiltersDto filters) {
        access.requireActivePillar();
        boolean anyStatus = filters.getMediationStatus() == null;
        Page<MediationCase> page = caseRepository.findWithFilters(filters.getEnrollmentId(), anyStatus,
                anyStatus ? null : filters.getMediationStatus().toOutcome(), filters.toPageable());
        Map<Integer, List<MediationSession>> sessions = findLiveSessions(page.getContent().stream().map(MediationCase::getId).toList());
        RecordNamesDto names = findNames(page.getContent().stream().map(MediationCase::getEnrollmentId).toList());
        return PaginatedResponseDto.from(page, mediationCase -> caseMapper.toDto(mediationCase, names,
                sessions.getOrDefault(mediationCase.getId(), List.of()), null, null));
    }

    /** One mediation with the lists {@code include} asks for ({@code sessions}, {@code documents}); 404 when missing or deleted. */
    public MediationCaseResponseDto getCase(final int caseId, final String include) {
        int pillarId = access.requireActivePillar();
        Set<String> included = Includes.parse(include, CASE_INCLUDES);
        MediationCase mediationCase = findCase(caseId);
        List<MediationSession> sessions = findLiveSessions(List.of(caseId)).getOrDefault(caseId, List.of());
        RecordNamesDto names = findNames(List.of(mediationCase.getEnrollmentId()));
        List<MediationSessionResponseDto> sessionDtos = included.contains("sessions")
                ? sessions.stream().map(session -> sessionMapper.toDto(session, mediationCase.getEnrollmentId(), names)).toList() : null;
        List<DocumentResponseDto> documents = included.contains("documents") ? listDocuments(mediationCase, names, pillarId) : null;
        return caseMapper.toDto(mediationCase, names, sessions, sessionDtos, documents);
    }

    /** A page of sittings, of one mediation or one survivor's mediations, in id order. */
    public PaginatedResponseDto<MediationSessionResponseDto> listSessions(final MediationSessionFiltersDto filters) {
        access.requireActivePillar();
        Page<MediationSession> page = sessionRepository.findWithFilters(filters.getMediationCaseId(), filters.getEnrollmentId(), filters.toPageable());
        return PaginatedResponseDto.from(page, sessionDtoMapper(page.getContent()));
    }

    /** One sitting; 404 when missing or removed. */
    public MediationSessionResponseDto getSession(final int sessionId) {
        access.requireActivePillar();
        return toSessionDto(findSession(sessionId));
    }

    /** The live sittings of one mediation, in number order; used by a legal case's {@code include=mediation}. */
    public List<MediationSessionResponseDto> listCaseSessions(final int caseId) {
        access.requireActivePillar();
        List<MediationSession> sessions = findLiveSessions(List.of(caseId)).getOrDefault(caseId, List.of());
        return sessions.stream().map(sessionDtoMapper(sessions)).toList();
    }

    /** The mediation each of these legal cases escalated from, by legal case id; no permission is checked. */
    public Map<Integer, Integer> findEscalatedFrom(final Collection<Integer> legalCaseIds) {
        if (legalCaseIds.isEmpty()) return Map.of();
        return caseRepository.findByEscalatedToLegalCaseIdInAndDeletedFalse(legalCaseIds).stream()
                .collect(Collectors.toMap(MediationCase::getEscalatedToLegalCaseId, MediationCase::getId));
    }

    /** A mediation that isn't deleted, or 404. */
    MediationCase findCase(final int caseId) {
        return caseRepository.findById(caseId).filter(found -> !found.isDeleted()).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** The mediation a write names in its body; 422 on {@code mediationCaseId} when there is none. */
    MediationCase findNamedCase(final int caseId) {
        return caseRepository.findById(caseId).filter(found -> !found.isDeleted())
                .orElseThrow(() -> ValidationException.field("mediationCaseId", "Choose a mediation."));
    }

    /** A sitting that isn't removed, or 404. */
    MediationSession findSession(final int sessionId) {
        return sessionRepository.findById(sessionId).filter(found -> !found.isDeleted()).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** One mediation as both channels read it, without the included lists; also what its writes return. */
    MediationCaseResponseDto toCaseDto(final MediationCase mediationCase) {
        return caseMapper.toDto(mediationCase, findNames(List.of(mediationCase.getEnrollmentId())),
                findLiveSessions(List.of(mediationCase.getId())).getOrDefault(mediationCase.getId(), List.of()), null, null);
    }

    /** One sitting as both channels read it; also what its writes return. */
    MediationSessionResponseDto toSessionDto(final MediationSession session) {
        return sessionDtoMapper(List.of(session)).apply(session);
    }

    /** Converts these sittings as read, with their mediations' survivors looked up once. */
    private Function<MediationSession, MediationSessionResponseDto> sessionDtoMapper(final List<MediationSession> sessions) {
        Map<Integer, Integer> enrollmentByCase = caseRepository.findAllById(sessions.stream().map(MediationSession::getMediationCaseId).distinct().toList())
                .stream().collect(Collectors.toMap(MediationCase::getId, MediationCase::getEnrollmentId));
        RecordNamesDto names = findNames(enrollmentByCase.values());
        return session -> sessionMapper.toDto(session, enrollmentByCase.get(session.getMediationCaseId()), names);
    }

    private Map<Integer, List<MediationSession>> findLiveSessions(final Collection<Integer> caseIds) {
        if (caseIds.isEmpty()) return Map.of();
        return sessionRepository.findByMediationCaseIdInAndDeletedFalseOrderBySessionNoAsc(caseIds).stream()
                .collect(Collectors.groupingBy(MediationSession::getMediationCaseId));
    }

    private List<DocumentResponseDto> listDocuments(final MediationCase mediationCase, final RecordNamesDto names, final int pillarId) {
        DocumentOwnerDto owner = new DocumentOwnerDto(DocumentOwnerType.MEDIATION_CASE, mediationCase.getId(), names.participantOf(mediationCase.getEnrollmentId()));
        return documentQueryService.listDocuments(owner, pillarId);
    }

    private RecordNamesDto findNames(final Collection<Integer> enrollmentIds) {
        return nameLookup.findNames(enrollmentIds, List.of(), List.of());
    }
}

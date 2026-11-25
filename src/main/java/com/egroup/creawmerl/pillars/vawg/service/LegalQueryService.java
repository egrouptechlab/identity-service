package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.vawg.dto.CourtSessionFiltersDto;
import com.egroup.creawmerl.pillars.vawg.dto.CourtSessionResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.LegalCaseIncludesDto;
import com.egroup.creawmerl.pillars.vawg.dto.LegalCaseResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationSessionResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.RecordNamesDto;
import com.egroup.creawmerl.pillars.vawg.dto.VawgRecordFiltersDto;
import com.egroup.creawmerl.pillars.vawg.mapper.CourtSessionMapper;
import com.egroup.creawmerl.pillars.vawg.mapper.LegalCaseMapper;
import com.egroup.creawmerl.pillars.vawg.model.CourtSession;
import com.egroup.creawmerl.pillars.vawg.model.LegalCase;
import com.egroup.creawmerl.pillars.vawg.repository.CourtSessionRepository;
import com.egroup.creawmerl.pillars.vawg.repository.LegalCaseRepository;
import com.egroup.creawmerl.shared.util.Includes;
import com.egroup.creawmerl.pillars.vawg.service.RecordNameLookup;
import com.egroup.creawmerl.pillars.vawg.service.VawgAccess;
import com.egroup.creawmerl.pillars.vawg.service.CounsellingSessionQueryService;
import com.egroup.creawmerl.pillars.vawg.service.MediationQueryService;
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

/**
 * Reads legal cases and their court sittings under the global {@code READ} gate. A case read can add its
 * {@code documents}, the survivor's {@code counselling}, its {@code courtSessions}, and the sittings of the
 * {@code mediation} it escalated from. All are subject to the same global read grant.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LegalQueryService {

    private static final String DOCUMENTS = "documents";
    private static final String COUNSELLING = "counselling";
    private static final String COURT_SESSIONS = "courtSessions";
    private static final String MEDIATION = "mediation";
    private static final Set<String> CASE_INCLUDES = Set.of(DOCUMENTS, COUNSELLING, COURT_SESSIONS, MEDIATION);

    private final LegalCaseRepository caseRepository;
    private final CourtSessionRepository sessionRepository;
    private final VawgAccess access;
    private final RecordNameLookup nameLookup;
    private final DocumentQueryService documentQueryService;
    private final CounsellingSessionQueryService counsellingQueryService;
    private final MediationQueryService mediationQueryService;
    private final LegalCaseMapper caseMapper;
    private final CourtSessionMapper sessionMapper;

    /** A page of legal cases, of one enrolment when {@code enrollmentId} is set, in id order. */
    public PaginatedResponseDto<LegalCaseResponseDto> listCases(final VawgRecordFiltersDto filters) {
        access.requireActivePillar();
        Page<LegalCase> page = caseRepository.findWithFilters(filters.getEnrollmentId(), filters.toPageable());
        return PaginatedResponseDto.from(page, caseDtoMapper(page.getContent()));
    }

    /** One legal case with the lists {@code include} asks for; 404 when missing or deleted. */
    public LegalCaseResponseDto getCase(final int caseId, final String include) {
        int pillarId = access.requireActivePillar();
        Set<String> included = Includes.parse(include, CASE_INCLUDES);
        LegalCase legalCase = findCase(caseId);
        RecordNamesDto names = findNames(List.of(legalCase));
        List<CourtSession> sessions = findLiveSessions(List.of(caseId)).getOrDefault(caseId, List.of());
        Integer mediationCaseId = mediationQueryService.findEscalatedFrom(List.of(caseId)).get(caseId);
        LegalCaseIncludesDto includes = LegalCaseIncludesDto.builder()
                .documents(included.contains(DOCUMENTS) ? documentQueryService.listDocuments(documentOwner(legalCase, names), pillarId) : null)
                .counselling(included.contains(COUNSELLING) ? counsellingQueryService.listEnrollmentSessions(legalCase.getEnrollmentId()) : null)
                .courtSessions(included.contains(COURT_SESSIONS) ? sessions.stream().map(sessionDtoMapper(sessions)).toList() : null)
                .mediation(included.contains(MEDIATION) ? mediationSessions(mediationCaseId) : null)
                .build();
        return caseMapper.toDto(legalCase, names, sessions, mediationCaseId, includes);
    }

    /** A page of court sittings, of one case or one survivor's cases, in id order. */
    public PaginatedResponseDto<CourtSessionResponseDto> listSessions(final CourtSessionFiltersDto filters) {
        access.requireActivePillar();
        Page<CourtSession> page = sessionRepository.findWithFilters(filters.getLegalCaseId(), filters.getEnrollmentId(), filters.toPageable());
        return PaginatedResponseDto.from(page, sessionDtoMapper(page.getContent()));
    }

    /** One court sitting; 404 when missing or removed. */
    public CourtSessionResponseDto getSession(final int sessionId) {
        access.requireActivePillar();
        return toSessionDto(findSession(sessionId));
    }

    /** A legal case that isn't deleted, or 404. */
    LegalCase findCase(final int caseId) {
        return caseRepository.findById(caseId).filter(found -> !found.isDeleted()).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** The case a sitting names in its body; 422 on {@code legalCaseId} when there is none. */
    LegalCase findNamedCase(final int caseId) {
        return caseRepository.findById(caseId).filter(found -> !found.isDeleted())
                .orElseThrow(() -> ValidationException.field("legalCaseId", "Choose a legal case."));
    }

    /** A sitting that isn't removed, or 404. */
    CourtSession findSession(final int sessionId) {
        return sessionRepository.findById(sessionId).filter(found -> !found.isDeleted()).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** One case as both channels read it, without the included lists; also what its writes return. */
    LegalCaseResponseDto toCaseDto(final LegalCase legalCase) {
        return caseDtoMapper(List.of(legalCase)).apply(legalCase);
    }

    /** One sitting as read; also what its writes return. */
    CourtSessionResponseDto toSessionDto(final CourtSession session) {
        return sessionDtoMapper(List.of(session)).apply(session);
    }

    /** The document owner of a case: its documents belong to the case and its survivor. */
    static DocumentOwnerDto documentOwner(final LegalCase legalCase, final RecordNamesDto names) {
        return new DocumentOwnerDto(DocumentOwnerType.LEGAL_CASE, legalCase.getId(), names.participantOf(legalCase.getEnrollmentId()));
    }

    /** Converts these cases as read, with their names, sittings and mediations looked up once. */
    private Function<LegalCase, LegalCaseResponseDto> caseDtoMapper(final List<LegalCase> cases) {
        List<Integer> caseIds = cases.stream().map(LegalCase::getId).toList();
        Map<Integer, List<CourtSession>> sessions = findLiveSessions(caseIds);
        Map<Integer, Integer> mediationCaseIds = mediationQueryService.findEscalatedFrom(caseIds);
        RecordNamesDto names = findNames(cases);
        return legalCase -> caseMapper.toDto(legalCase, names, sessions.getOrDefault(legalCase.getId(), List.of()),
                mediationCaseIds.get(legalCase.getId()), LegalCaseIncludesDto.NONE);
    }

    /** Converts these sittings as read, with their cases' survivors looked up once. */
    private Function<CourtSession, CourtSessionResponseDto> sessionDtoMapper(final List<CourtSession> sessions) {
        Map<Integer, Integer> enrollmentByCase = caseRepository.findAllById(sessions.stream().map(CourtSession::getLegalCaseId).distinct().toList())
                .stream().collect(Collectors.toMap(LegalCase::getId, LegalCase::getEnrollmentId));
        RecordNamesDto names = nameLookup.findNames(enrollmentByCase.values(), List.of(), List.of());
        return session -> sessionMapper.toDto(session, enrollmentByCase.get(session.getLegalCaseId()), names);
    }

    private List<MediationSessionResponseDto> mediationSessions(final Integer mediationCaseId) {
        return mediationCaseId == null ? List.of() : mediationQueryService.listCaseSessions(mediationCaseId);
    }

    private Map<Integer, List<CourtSession>> findLiveSessions(final Collection<Integer> caseIds) {
        if (caseIds.isEmpty()) return Map.of();
        return sessionRepository.findByLegalCaseIdInAndDeletedFalseOrderBySessionNoAsc(caseIds).stream()
                .collect(Collectors.groupingBy(CourtSession::getLegalCaseId));
    }

    private RecordNamesDto findNames(final List<LegalCase> cases) {
        return nameLookup.findNames(cases.stream().map(LegalCase::getEnrollmentId).toList(), List.of(),
                cases.stream().map(LegalCase::getAdvocateProfessionalId).toList());
    }
}

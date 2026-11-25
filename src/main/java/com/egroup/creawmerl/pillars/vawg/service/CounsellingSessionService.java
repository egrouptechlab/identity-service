package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.enrolment.service.StageEngine;
import com.egroup.creawmerl.platform.people.model.AssigneeRole;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.vawg.dto.CounsellingSessionResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.CounsellingSessionResultDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateCounsellingSessionDto;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateCounsellingSessionDto;
import com.egroup.creawmerl.pillars.vawg.mapper.CounsellingSessionMapper;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSession;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSessionType;
import com.egroup.creawmerl.pillars.vawg.model.ServicePath;
import com.egroup.creawmerl.pillars.vawg.repository.CounsellingSessionRepository;
import com.egroup.creawmerl.pillars.vawg.service.AssigneeChecks;
import com.egroup.creawmerl.pillars.vawg.service.VawgAccess;
import com.egroup.creawmerl.pillars.vawg.service.ServicePathService;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/**
 * Logs and corrects counselling sessions, from the portal and the app's {@code VAWG_COUNSELLING_SESSION} form,
 * with the same rules (portal contract, Business rules): the server numbers sessions per enrolment (removed
 * ones count), a session never moves to another survivor, and at most one counsellor, who must be in the
 * counsellors list. Needs {@code COUNSELLING_LOG} on VAWG. Each write is one transaction with its audit rows,
 * and moves the enrolment's last activity.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CounsellingSessionService {

    private final CounsellingSessionRepository sessionRepository;
    private final CounsellingSessionQueryService queryService;
    private final VawgAccess access;
    private final AssigneeChecks assigneeChecks;
    private final ServicePathService servicePathService;
    private final StageEngine stageEngine;
    private final CounsellingSessionMapper sessionMapper;
    private final Clock clock;

    /** Logs a session from the portal; 422 when a rule fails. */
    @Auditable
    @Transactional
    public CounsellingSessionResponseDto logSession(final CreateCounsellingSessionDto dto) {
        int pillarId = access.requireActivePillar();
        access.requireEnrollment(dto.getEnrollmentId(), pillarId);
        CounsellingSession session = saveNewSession(dto, pillarId, false, clock.instant());
        return queryService.toResponseDto(session);
    }

    /**
     * Logs a session from the app: the counsellor is required and the {@code COUNSELLING} path must be open
     * (422 {@code PATH_NOT_ACTIVE}). A {@code clientId} already logged returns that session and changes nothing.
     */
    @Auditable
    @Transactional
    public CounsellingSessionResultDto logFieldSession(final CreateCounsellingSessionDto dto, final Instant occurredAt) {
        int pillarId = access.requireActivePillar();
        if (dto.getClientId() == null) throw ValidationException.field("clientId", UserMessages.REQUIRED);
        Optional<CounsellingSession> earlier = sessionRepository.findByClientId(dto.getClientId().toString());
        if (earlier.isPresent()) {
            log.debug("[VAWG][CounsellingSession] replayed field session, returning the earlier one: sessionId={}", earlier.get().getId());
            return new CounsellingSessionResultDto(queryService.toResponseDto(requireSameEnrollment(earlier.get(), dto.getEnrollmentId())), false);
        }
        access.requireEnrollment(dto.getEnrollmentId(), pillarId);
        servicePathService.requireOpenPath(dto.getEnrollmentId(), ServicePath.COUNSELLING);
        CounsellingSession session = saveNewSession(dto, pillarId, true, occurredAt);
        return new CounsellingSessionResultDto(queryService.toResponseDto(session), true);
    }

    /** Corrects a session's date, type, counsellor or notes; 404 when missing or removed. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public CounsellingSessionResponseDto correctSession(final int sessionId, final UpdateCounsellingSessionDto dto) {
        int pillarId = access.requireActivePillar();
        CounsellingSession session = queryService.findSession(sessionId);
        if (dto.getSessionDate() != null) session.setSessionDate(dto.getSessionDate());
        if (dto.getSessionType() != null) session.setSessionType(dto.getSessionType());
        if (dto.getNotes() != null) session.setNotes(trimToNull(dto.getNotes()));
        if (dto.changesCounsellor()) changeCounsellor(session, dto, pillarId);
        sessionRepository.save(session);
        log.info("[VAWG][CounsellingSession] session corrected: sessionId={}, counsellorChanged={}", sessionId, dto.changesCounsellor());
        return queryService.toResponseDto(session);
    }

    /** Numbers, types and saves a new session, and moves the enrolment's last activity. */
    private CounsellingSession saveNewSession(final CreateCounsellingSessionDto dto, final int pillarId, final boolean counsellorRequired,
                                              final Instant occurredAt) {
        assigneeChecks.requirePerson("counsellor", AssigneeRole.COUNSELLOR, pillarId, dto.getCounsellorUserId(),
                dto.getCounsellorProfessionalId(), trimToNull(dto.getCounsellorName()), counsellorRequired);
        int sessionNo = sessionRepository.findLastSessionNo(dto.getEnrollmentId()) + 1;
        CounsellingSession session = sessionMapper.toNewSession(dto, sessionNo, decideType(dto));
        sessionRepository.saveAndFlush(session);
        log.info("[VAWG][CounsellingSession] session logged: sessionId={}, enrollmentId={}, sessionNo={}, sessionType={}", session.getId(), dto.getEnrollmentId(), sessionNo, session.getSessionType());
        stageEngine.recordActivity(dto.getEnrollmentId(), occurredAt);
        return session;
    }

    /** The type sent, else psychological first aid for the enrolment's first session and a follow-up after it. */
    private CounsellingSessionType decideType(final CreateCounsellingSessionDto dto) {
        if (dto.getSessionType() != null) return dto.getSessionType();
        return sessionRepository.existsByEnrollmentIdAndDeletedFalse(dto.getEnrollmentId())
                ? CounsellingSessionType.FOLLOW_UP : CounsellingSessionType.PSYCHOLOGICAL_FIRST_AID;
    }

    /** Sets the counsellor to exactly what was sent; a newly linked person must be in the counsellors list. */
    private void changeCounsellor(final CounsellingSession session, final UpdateCounsellingSessionDto dto, final int pillarId) {
        String typedName = trimToNull(dto.getCounsellorName());
        boolean sameLink = Objects.equals(session.getCounsellorUserId(), dto.getCounsellorUserId())
                && Objects.equals(session.getCounsellorProfessionalId(), dto.getCounsellorProfessionalId());
        assigneeChecks.requireOnePerson("counsellor", dto.getCounsellorUserId(), dto.getCounsellorProfessionalId(), typedName, false);
        if (!sameLink) {
            assigneeChecks.requireAssignable("counsellor", AssigneeRole.COUNSELLOR, pillarId, dto.getCounsellorUserId(), dto.getCounsellorProfessionalId());
        }
        session.setCounsellorUserId(dto.getCounsellorUserId());
        session.setCounsellorProfessionalId(dto.getCounsellorProfessionalId());
        session.setCounsellorName(typedName);
    }

    /** A replayed {@code clientId} must be the same enrolment's session; another's → 422. */
    private static CounsellingSession requireSameEnrollment(final CounsellingSession earlier, final int enrollmentId) {
        if (earlier.getEnrollmentId() != enrollmentId) {
            throw ValidationException.duplicate("clientId", "This clientId was already used for another record.");
        }
        return earlier;
    }
}

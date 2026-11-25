package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.vawg.dto.CounsellingSessionResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.RecordNamesDto;
import com.egroup.creawmerl.pillars.vawg.dto.VawgRecordFiltersDto;
import com.egroup.creawmerl.pillars.vawg.mapper.CounsellingSessionMapper;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSession;
import com.egroup.creawmerl.pillars.vawg.repository.CounsellingSessionRepository;
import com.egroup.creawmerl.pillars.vawg.service.RecordNameLookup;
import com.egroup.creawmerl.pillars.vawg.service.VawgAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Reads counselling sessions under the global {@code READ} gate. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CounsellingSessionQueryService {

    private final CounsellingSessionRepository sessionRepository;
    private final VawgAccess access;
    private final RecordNameLookup nameLookup;
    private final CounsellingSessionMapper sessionMapper;

    /** A page of sessions, of one enrolment when {@code enrollmentId} is set, in id order. */
    public PaginatedResponseDto<CounsellingSessionResponseDto> listSessions(final VawgRecordFiltersDto filters) {
        access.requireActivePillar();
        Page<CounsellingSession> page = sessionRepository.findWithFilters(filters.getEnrollmentId(), filters.toPageable());
        RecordNamesDto names = findNames(page.getContent());
        return PaginatedResponseDto.from(page, session -> sessionMapper.toDto(session, names));
    }

    /** One session; 404 when missing or removed. */
    public CounsellingSessionResponseDto getSession(final int sessionId) {
        access.requireActivePillar();
        return toResponseDto(findSession(sessionId));
    }

    /** The enrolment's live sessions, in number order; used by a legal case's {@code include=counselling}. */
    public List<CounsellingSessionResponseDto> listEnrollmentSessions(final int enrollmentId) {
        access.requireActivePillar();
        List<CounsellingSession> sessions = sessionRepository.findByEnrollmentIdAndDeletedFalseOrderBySessionNoAsc(enrollmentId);
        RecordNamesDto names = findNames(sessions);
        return sessions.stream().map(session -> sessionMapper.toDto(session, names)).toList();
    }

    /** A session that isn't removed, or 404. */
    CounsellingSession findSession(final int sessionId) {
        return sessionRepository.findById(sessionId).filter(found -> !found.isDeleted())
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** One session as both channels read it; also what the writes return. */
    CounsellingSessionResponseDto toResponseDto(final CounsellingSession session) {
        return sessionMapper.toDto(session, findNames(List.of(session)));
    }

    private RecordNamesDto findNames(final List<CounsellingSession> sessions) {
        return nameLookup.findNames(sessions.stream().map(CounsellingSession::getEnrollmentId).toList(),
                sessions.stream().map(CounsellingSession::getCounsellorUserId).toList(),
                sessions.stream().map(CounsellingSession::getCounsellorProfessionalId).toList());
    }
}

package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.CreateGrantApplicationDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationResponseDto;
import com.egroup.creawmerl.pillars.wee.mapper.GrantApplicationMapper;
import com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantApplication;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantApplicationRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/**
 * Creates grant applications on the portal (portal contract, Grants). An application is for a
 * participant or an organisation, under an active WEE project, and starts at {@code ACTIVE}, or at
 * {@code PREPARED} with the creator as its preparer, which needs {@code GRANT_PREPARE}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GrantApplicationIntakeService {

    private final WeeGrantApplicationRepository applicationRepository;
    private final GrantApplicationQueryService queryService;
    private final GrantAccess access;
    private final ProjectService projectService;
    private final ParticipantDirectoryService participantDirectory;
    private final GrantApplicationMapper applicationMapper;
    private final Clock clock;

    /** The new application; 422 when a field fails its rule, 403 when starting it prepared without {@code GRANT_PREPARE}. */
    @Auditable
    @Transactional
    public GrantApplicationResponseDto createApplication(final CreateGrantApplicationDto dto) {
        requireOneApplicant(dto);
        requireWeeProject(dto.getProjectId());
        WeeGrantApplication application = applicationMapper.toNewApplication(dto);
        if (dto.getStatus() == GrantApplicationStatus.PREPARED) {
            access.requireStep(PermissionCode.GRANT_PREPARE);
            application.setApplicationStatus(GrantApplicationStatus.PREPARED);
            application.setPreparedBy(CurrentUser.requireId());
            application.setPreparedAt(clock.instant());
        } else if (dto.getStatus() != null && dto.getStatus() != GrantApplicationStatus.ACTIVE) {
            throw ValidationException.field("status", "A new application is ACTIVE or PREPARED.");
        }
        applicationRepository.saveAndFlush(application);
        log.info("[WEE][GrantApplication] application created from the portal: applicationId={}, projectId={}, enrollmentId={}, status={}", application.getId(), application.getProjectId(), application.getEnrollmentId(), application.getApplicationStatus());
        return queryService.toResponseDto(application);
    }

    /** 422 unless the project is an active WEE project. */
    void requireWeeProject(final int projectId) {
        if (!projectService.isActiveProjectOf(projectId, access.findWeePillarId())) {
            throw ValidationException.field("projectId", "Choose an active WEE project.");
        }
    }

    private void requireOneApplicant(final CreateGrantApplicationDto dto) {
        if ((dto.getParticipantId() == null) == (dto.getOrganisationId() == null)) {
            throw ValidationException.field("participantId", "Choose a participant or an organisation, not both.");
        }
        if (dto.getParticipantId() != null && !participantDirectory.isLiveParticipant(dto.getParticipantId())) {
            throw ValidationException.field("participantId", "Choose a registered participant.");
        }
        if (dto.getOrganisationId() != null && !participantDirectory.isLiveOrganisation(dto.getOrganisationId())) {
            throw ValidationException.field("organisationId", "Choose a registered organisation.");
        }
    }
}

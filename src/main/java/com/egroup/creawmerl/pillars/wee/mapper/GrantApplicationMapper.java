package com.egroup.creawmerl.pillars.wee.mapper;

import com.egroup.creawmerl.pillars.wee.dto.CreateGrantApplicationDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationIncludesDto;
import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationNamesDto;
import com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantApplication;
import com.egroup.creawmerl.pillars.wee.dto.WeeGrantApplicationCaptureResultDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.projects.dto.ProjectSnapshotDto;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/** Translates grant applications between their rows and their API shapes. */
@Component
public class GrantApplicationMapper {

    /** The field app's grant application form. */
    public static final String APPLICATION_FORM = "WEE_GRANT_APPLICATION";

    /** A new portal application, before its sign-off fields are set. */
    public WeeGrantApplication toNewApplication(final CreateGrantApplicationDto dto) {
        WeeGrantApplication application = new WeeGrantApplication();
        application.setProjectId(dto.getProjectId());
        application.setParticipantId(dto.getParticipantId());
        application.setOrganisationId(dto.getOrganisationId());
        application.setRequestedAmount(dto.getRequestedAmount());
        application.setNotes(trimToNull(dto.getNotes()));
        application.setApplicationStatus(GrantApplicationStatus.ACTIVE);
        return application;
    }

    /** The application with its names; the include lists are {@code null} unless asked for. */
    public GrantApplicationResponseDto toDto(final WeeGrantApplication application, final GrantApplicationNamesDto names,
                                             final Integer awardId, final GrantApplicationIncludesDto includes) {
        GrantApplicationStatus status = application.getApplicationStatus();
        ProjectSnapshotDto project = names.projects().get(application.getProjectId());
        return GrantApplicationResponseDto.builder()
                .id(application.getId())
                .createdAt(application.getCreatedAt())
                .updatedAt(application.getUpdatedAt())
                .status(status)
                .statusDescription(application.getStatusDescription())
                .projectId(application.getProjectId())
                .projectName(project == null ? null : project.getName())
                .projectPillarId(project == null ? null : project.getPillarId())
                .participantId(application.getParticipantId())
                .participantName(names.participants().get(application.getParticipantId()))
                .organisationId(application.getOrganisationId())
                .organisationName(names.organisations().get(application.getOrganisationId()))
                .enrollmentId(application.getEnrollmentId())
                .requestedAmount(application.getRequestedAmount())
                .notes(application.getNotes())
                .clientId(application.getClientId())
                .stageIndex(status == GrantApplicationStatus.DECLINED ? null : status.ordinal())
                .preparedBy(application.getPreparedBy())
                .preparedAt(application.getPreparedAt())
                .reviewedBy(application.getReviewedBy())
                .reviewedAt(application.getReviewedAt())
                .approvedBy(application.getApprovedBy())
                .approvedAt(application.getApprovedAt())
                .reportingAwardId(status == GrantApplicationStatus.APPROVED ? awardId : null)
                .award(includes.award())
                .disbursements(includes.disbursements())
                .reports(includes.reports())
                .documents(includes.documents())
                .build();
    }

    /** The field form's record of a saved application. */
    public WeeGrantApplicationCaptureResultDto toFieldRecordCaptureResult(final WeeGrantApplication application, final List<DocumentResponseDto> documents, final boolean created) {
        Map<String, Object> answers = new LinkedHashMap<>();
        answers.put("projectId", application.getProjectId());
        answers.put("requestedAmount", application.getRequestedAmount());
        return WeeGrantApplicationCaptureResultDto.builder()
                .id(application.getId())
                .table(WeeGrantApplication.TABLE)
                .formCode(APPLICATION_FORM)
                .clientId(application.getClientId())
                .createdAt(application.getCreatedAt())
                .answers(answers)
                .documents(documents)
                .created(created)
                .build();
    }
}

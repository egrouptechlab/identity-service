package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationRequestDto;
import com.egroup.creawmerl.pillars.wee.dto.WeeGrantApplicationCaptureResultDto;
import com.egroup.creawmerl.pillars.wee.service.WeeEnrollmentAccess;
import com.egroup.creawmerl.pillars.wee.dto.GrantApplicationAnswersDto;
import com.egroup.creawmerl.pillars.wee.mapper.GrantApplicationMapper;
import com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus;
import com.egroup.creawmerl.pillars.wee.model.WeeGrantApplication;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantApplicationRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentCaptureService;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.model.SourceChannel;
import com.egroup.creawmerl.platform.enrolment.service.StageEngine;
import com.egroup.creawmerl.shared.exception.ValidationException;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * {@code WEE_GRANT_APPLICATION} from the field app (mobile contract): an application for the participant's
 * WEE enrolment, under the active WEE project the app names, entering the portal's sign-off at
 * {@code ACTIVE}. One live application per enrolment; a replayed {@code clientId} returns the first.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GrantFieldApplicationService {

    static final String STAGE = "GRANT_APPLICATION";

    private final WeeGrantApplicationRepository applicationRepository;
    private final GrantApplicationIntakeService intakeService;
    private final WeeEnrollmentAccess enrollmentAccess;
    private final DocumentCaptureService documentCaptureService;
    private final DocumentQueryService documentQueryService;
    private final StageEngine stageEngine;
    private final GrantApplicationMapper applicationMapper;

    /** The saved application; 422 {@code DUPLICATE} for a second live one, 422 for an answer that fails its rule. */
    @Auditable(payloadIndex = 2)
    @Transactional
    public WeeGrantApplicationCaptureResultDto recordApplication(final int participantId, final String pillar, final GrantApplicationRequestDto request) {
        LiveEnrollmentDto enrollment = enrollmentAccess.requireParticipantWEEEnrollment(participantId, pillar);
        GrantApplicationAnswersDto answers = request.getAnswers();
        Optional<WeeGrantApplication> replay = applicationRepository.findByClientId(request.getClientId().toString());
        if (replay.isPresent()) {
            log.debug("[WEE][GrantApplication] replayed field application, returning the earlier one: applicationId={}", replay.get().getId());
            return applicationMapper.toFieldRecordCaptureResult(requireSameEnrollment(replay.get(), enrollment), listDocuments(replay.get()), false);
        }
        if (applicationRepository.existsByEnrollmentIdAndDeletedFalseAndStatusNot(enrollment.id(), GrantApplicationStatus.DECLINED.name())) {
            throw ValidationException.duplicate("clientId", "This participant already has a grant application.");
        }
        intakeService.requireWeeProject(answers.getProjectId());

        WeeGrantApplication application = new WeeGrantApplication();
        application.setProjectId(answers.getProjectId());
        application.setParticipantId(participantId);
        application.setEnrollmentId(enrollment.id());
        application.setRequestedAmount(answers.getRequestedAmount());
        application.setClientId(request.getClientId().toString());
        application.setApplicationStatus(GrantApplicationStatus.ACTIVE);
        applicationRepository.saveAndFlush(application);
        log.info("[WEE][GrantApplication] application recorded from the field app: applicationId={}, projectId={}, enrollmentId={}", application.getId(), application.getProjectId(), enrollment.id());

        List<DocumentResponseDto> documents = documentCaptureService.attachFieldDocuments(ownerOf(application), GrantApplicationMapper.APPLICATION_FORM,
                enrollment.pillarId(), request.getDocuments());
        stageEngine.advanceTo(enrollment.id(), STAGE, SourceChannel.MOBILE, request.getOccurredAt());
        return applicationMapper.toFieldRecordCaptureResult(application, documents, true);
    }

    private static WeeGrantApplication requireSameEnrollment(final WeeGrantApplication earlier, final LiveEnrollmentDto enrollment) {
        if (!enrollment.id().equals(earlier.getEnrollmentId())) {
            throw ValidationException.duplicate("clientId", "This clientId belongs to another participant's application.");
        }
        return earlier;
    }

    private List<DocumentResponseDto> listDocuments(final WeeGrantApplication application) {
        return documentQueryService.listDocuments(ownerOf(application), null);
    }

    private static DocumentOwnerDto ownerOf(final WeeGrantApplication application) {
        return new DocumentOwnerDto(DocumentOwnerType.GRANT_APPLICATION, application.getId(), application.getParticipantId());
    }
}

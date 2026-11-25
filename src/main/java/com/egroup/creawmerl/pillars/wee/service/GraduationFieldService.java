package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.GraduationAnswersDto;
import com.egroup.creawmerl.pillars.wee.mapper.BdsMapper;
import com.egroup.creawmerl.pillars.wee.model.GraduationStatus;
import com.egroup.creawmerl.pillars.wee.model.WeeGraduation;
import com.egroup.creawmerl.pillars.wee.repository.WeeGraduationRepository;
import com.egroup.creawmerl.pillars.wee.dto.GraduationRequestDto;
import com.egroup.creawmerl.pillars.wee.dto.WeeGraduationCaptureResultDto;
import com.egroup.creawmerl.pillars.wee.service.WeeEnrollmentAccess;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentCaptureService;
import com.egroup.creawmerl.platform.documents.service.DocumentQueryService;
import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.model.SourceChannel;
import com.egroup.creawmerl.platform.enrolment.service.StageEngine;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ValidationException;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * {@code WEE_GRADUATION} from the field app (mobile contract). It is locked (422 {@code FORM_LOCKED}) until
 * the pillar lead approves the graduation; saving records the exit details and the certificate, makes the
 * graduation {@code GRADUATED} and moves the enrolment to {@code GRADUATION}. It can't be undone from the app.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GraduationFieldService {

    static final String STAGE = "GRADUATION";

    private final WeeGraduationRepository graduationRepository;
    private final WeeEnrollmentAccess enrollmentAccess;
    private final DocumentCaptureService documentCaptureService;
    private final DocumentQueryService documentQueryService;
    private final StageEngine stageEngine;
    private final BdsMapper bdsMapper;

    /** The graduated record; a replayed {@code clientId} returns it unchanged. */
    @Auditable(payloadIndex = 2)
    @Transactional
    public WeeGraduationCaptureResultDto recordGraduation(final int participantId, final String pillar, final GraduationRequestDto request) {
        LiveEnrollmentDto enrollment = enrollmentAccess.requireParticipantWEEEnrollment(participantId, pillar);
        GraduationAnswersDto answers = request.getAnswers();
        WeeGraduation graduation = graduationRepository.findByEnrollmentId(enrollment.id()).filter(found -> !found.isDeleted())
                .orElseThrow(GraduationFieldService::locked);
        String clientId = request.getClientId().toString();
        if (graduation.getGraduationStatus() == GraduationStatus.GRADUATED && clientId.equals(graduation.getClientId())) {
            log.debug("[WEE][Graduation] replayed field graduation, returning the earlier one: graduationId={}", graduation.getId());
            return bdsMapper.toGraduationResult(graduation, documentQueryService.listDocuments(ownerOf(graduation, participantId), null), false);
        }
        if (graduation.getGraduationStatus() != GraduationStatus.APPROVED) {
            throw locked();
        }

        bdsMapper.applyGraduation(graduation, clientId, answers);
        graduation.setGraduationStatus(GraduationStatus.GRADUATED);
        graduationRepository.saveAndFlush(graduation);
        log.info("[WEE][Graduation] participant graduated: graduationId={}, enrollmentId={}", graduation.getId(), enrollment.id());
        List<DocumentResponseDto> documents = documentCaptureService.attachFieldDocuments(ownerOf(graduation, participantId),
                BdsMapper.GRADUATION_FORM, enrollment.pillarId(), request.getDocuments());
        stageEngine.advanceTo(enrollment.id(), STAGE, SourceChannel.MOBILE, request.getOccurredAt());
        return bdsMapper.toGraduationResult(graduation, documents, true);
    }

    private static DocumentOwnerDto ownerOf(final WeeGraduation graduation, final int participantId) {
        return new DocumentOwnerDto(DocumentOwnerType.GRADUATION, graduation.getId(), participantId);
    }

    private static ValidationException locked() {
        return new ValidationException(ErrorCode.FORM_LOCKED, "The graduation form opens once the pillar lead approves the graduation.", List.of());
    }
}

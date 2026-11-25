package com.egroup.creawmerl.platform.enrolment.mapper;

import com.egroup.creawmerl.platform.documents.dto.RequiredDocumentResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.CreateEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.dto.CreatePillarEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.dto.EnrollmentAnswersDto;
import com.egroup.creawmerl.platform.enrolment.dto.EnrollmentResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.EnrollmentStagesDto;
import com.egroup.creawmerl.platform.enrolment.dto.EnrollmentSummaryDto;
import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.dto.PillarEnrollmentResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.PillarPartsDto;
import com.egroup.creawmerl.platform.enrolment.model.Enrollment;
import com.egroup.creawmerl.platform.participants.dto.ParticipantEnrolmentDto;
import com.egroup.creawmerl.platform.participants.dto.ParticipantSummaryDto;
import com.egroup.creawmerl.platform.pipeline.dto.StageResponseDto;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

/**
 * Builds enrolment rows from both channels and converts them to the field app's {@code Enrolment} and
 * caseload rows, the portal register's rows, and the participant's enrolment list.
 */
@Component
public class EnrollmentMapper {

    /** The entry category of enrolments made in the field app and through a portal registration. */
    public static final String INTAKE = "Intake";
    /** The entry category of enrolments made by accepting an internal referral. */
    public static final String REFERRAL_INTAKE = "Referral intake";

    /** A field enrolment: the app's {@code clientId}, answers and time. */
    public Enrollment toNewEnrollment(final int participantId, final CreateEnrollmentDto dto) {
        Enrollment enrollment = newEnrollment(dto.getPillarId(), INTAKE, toStoredAnswers(dto.getAnswers()), dto.getEnrolledAt());
        enrollment.setParticipantId(participantId);
        enrollment.setClientId(dto.getClientId().toString());
        return enrollment;
    }

    /** A portal enrolment of a participant or an organisation, made now. */
    public Enrollment toNewEnrollment(final int pillarId, final CreatePillarEnrollmentDto dto, final Instant now) {
        Enrollment enrollment = newEnrollment(pillarId, dto.getEntryCategory().trim(), toStoredAnswers(dto.getAnswers()), now);
        enrollment.setParticipantId(dto.getParticipantId());
        enrollment.setOrganisationId(dto.getOrganisationId());
        return enrollment;
    }

    /** An enrolment the portal makes as a side effect: a registration with {@code enrolInPillarId}, or an accepted referral. */
    public Enrollment toPortalEnrollment(final int participantId, final int pillarId, final String entryCategory, final Instant now) {
        Enrollment enrollment = newEnrollment(pillarId, entryCategory, null, now);
        enrollment.setParticipantId(participantId);
        return enrollment;
    }

    private static Enrollment newEnrollment(final int pillarId, final String entryCategory, final Map<String, Object> answers, final Instant enrolledAt) {
        Enrollment enrollment = new Enrollment();
        enrollment.setPillarId(pillarId);
        enrollment.setEntryCategory(entryCategory);
        enrollment.setAnswers(answers);
        enrollment.setEnrolledAt(enrolledAt);
        enrollment.setLastActivityAt(enrolledAt);
        return enrollment;
    }

    private static Map<String, Object> toStoredAnswers(final EnrollmentAnswersDto answers) {
        if (answers == null) return null;
        Map<String, Object> values = new LinkedHashMap<>();
        if (answers.getReferralSource() != null) values.put("referralSource", answers.getReferralSource());
        if (answers.getViolenceTypes() != null) values.put("violenceTypes", List.copyOf(answers.getViolenceTypes()));
        if (answers.getServicePaths() != null) values.put("servicePaths", List.copyOf(answers.getServicePaths()));
        return values;
    }

    /** The field app's {@code Enrolment}. */
    public EnrollmentResponseDto toResponseDto(final Enrollment enrollment, final ParticipantSummaryDto participant, final EnrollmentStagesDto stages,
                                               final PillarPartsDto pillarParts, final List<RequiredDocumentResponseDto> documents) {
        return EnrollmentResponseDto.builder()
                .id(enrollment.getId())
                .participant(participant)
                .pillarId(enrollment.getPillarId())
                .status(enrollment.getEnrollmentStatus())
                .stageCode(stages.stageCode())
                .enrolledAt(enrollment.getEnrolledAt())
                .lastActivityAt(enrollment.getLastActivityAt())
                .skippedStageCodes(stages.skippedStageCodes())
                .closedStageCodes(stages.closedStageCodes())
                .servicePaths(pillarParts.servicePaths())
                .graduation(pillarParts.graduation())
                .answers(enrollment.getAnswers())
                .progress(pillarParts.progress())
                .documents(documents)
                .build();
    }

    /** A caseload row. */
    public EnrollmentSummaryDto toSummaryDto(final Enrollment enrollment, final ParticipantSummaryDto participant, final String stageCode) {
        return EnrollmentSummaryDto.builder()
                .id(enrollment.getId())
                .participant(participant)
                .pillarId(enrollment.getPillarId())
                .status(enrollment.getEnrollmentStatus())
                .stageCode(stageCode)
                .enrolledAt(enrollment.getEnrolledAt())
                .lastActivityAt(enrollment.getLastActivityAt())
                .build();
    }

    /** A portal register row; {@code currentStage} is {@code null} without one, {@code recordName} whoever is enrolled. */
    public PillarEnrollmentResponseDto toPillarResponseDto(final Enrollment enrollment, final String participantName, final String participantCreawId,
                                                           final String organisationName, final StageResponseDto currentStage,
                                                           final Instant currentStageDate, final Map<String, Object> pillarFields) {
        return PillarEnrollmentResponseDto.builder()
                .id(enrollment.getId())
                .createdAt(enrollment.getCreatedAt())
                .updatedAt(enrollment.getUpdatedAt())
                .status(enrollment.getStatus())
                .statusDescription(enrollment.getStatusDescription())
                .deleted(enrollment.isDeleted())
                .pillarId(enrollment.getPillarId())
                .participantId(enrollment.getParticipantId())
                .participantName(participantName)
                .participantCreawId(participantCreawId)
                .organisationId(enrollment.getOrganisationId())
                .organisationName(organisationName)
                .recordName(participantName != null ? participantName : organisationName)
                .entryCategory(enrollment.getEntryCategory())
                .enrollmentStatus(enrollment.getEnrollmentStatus())
                .currentStageId(enrollment.getCurrentStageId())
                .currentStage(currentStage == null ? null : currentStage.name())
                .currentStageDate(currentStageDate)
                .answers(enrollment.getAnswers())
                .enrolledAt(enrollment.getEnrolledAt())
                .enrolledBy(enrollment.getEnrolledBy())
                .lastActivityAt(enrollment.getLastActivityAt())
                .pillarFields(pillarFields)
                .build();
    }

    /** A live enrolment as other modules point to it. */
    public LiveEnrollmentDto toLiveDto(final Enrollment enrollment) {
        return new LiveEnrollmentDto(enrollment.getId(), enrollment.getParticipantId(), enrollment.getPillarId(),
                enrollment.getCurrentStageId(), enrollment.getEntryCategory());
    }

    /** One live enrolment, as {@code participants} lists it. */
    public ParticipantEnrolmentDto toParticipantEnrolmentDto(final Enrollment enrollment, final String stageCode) {
        return ParticipantEnrolmentDto.builder()
                .id(enrollment.getId())
                .pillarId(enrollment.getPillarId())
                .status(enrollment.getEnrollmentStatus() == null ? null : enrollment.getEnrollmentStatus().name())
                .stageCode(stageCode)
                .enrolledAt(enrollment.getEnrolledAt())
                .lastActivityAt(enrollment.getLastActivityAt())
                .build();
    }
}

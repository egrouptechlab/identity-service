package com.egroup.creawmerl.platform.programmes.mapper;

import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;
import lombok.extern.slf4j.Slf4j;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.RecordedByDto;
import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.model.*;
import org.springframework.stereotype.Component;
import java.time.ZoneOffset;
import java.util.List;
import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

@Slf4j
@Component
public class GroupActivityMapper {
    public ActivitySession toSrhrSession(final ProgrammeGroup group, final SrhrGroupSessionRequestDto dto,
                                         final int typeId, final Integer topicId) {
        var answers = dto.getAnswers();
        var row = newSession(group, dto.getClientId().toString());
        row.setSessionDate(answers.getSessionDate() == null
                ? dto.getOccurredAt().atZone(ZoneOffset.UTC).toLocalDate() : answers.getSessionDate());
        row.setActivityTypeId(typeId);
        row.setActivityTopicId(topicId);
        row.setVenue(trimToNull(answers.getVenue()));
        row.setContentSummary(answers.getTopic().trim());
        row.setReferralsMade(answers.getReferralsMade());
        applyFacilitator(row, answers.getFacilitator());
        return row;
    }

    public ActivitySession toWeeSession(final ProgrammeGroup group, final WeeGroupTrainingSessionRequestDto dto) {
        var answers = dto.getAnswers();
        var row = newSession(group, dto.getClientId().toString());
        row.setSessionDate(answers.getSessionDate());
        row.setTrainingModuleCode(answers.getTrainingModule());
        row.setTrainingTopicCode(answers.getTopic());
        row.setDurationCode(answers.getDuration());
        row.setVenue(trimToNull(answers.getVenue()));
        applyFacilitator(row, answers.getTrainer());
        return row;
    }

    public SrhrGroupSessionAnswersDto toSrhrAnswers(final ActivitySession row, final String typeCode,
                                                    final String topicCode, final String facilitatorName) {
        return SrhrGroupSessionAnswersDto.builder().sessionDate(row.getSessionDate()).activityType(typeCode)
                .topicArea(topicCode).topic(row.getContentSummary()).facilitator(toFacilitator(row, facilitatorName))
                .venue(row.getVenue()).referralsMade(row.getReferralsMade()).build();
    }

    public WeeGroupTrainingSessionAnswersDto toWeeAnswers(final ActivitySession row, final String facilitatorName) {
        return WeeGroupTrainingSessionAnswersDto.builder().sessionDate(row.getSessionDate())
                .trainingModule(row.getTrainingModuleCode()).topic(row.getTrainingTopicCode())
                .duration(row.getDurationCode()).venue(row.getVenue()).trainer(toFacilitator(row, facilitatorName)).build();
    }

    public GroupAttendanceAnswersDto toAttendanceAnswers(final List<ActivityAttendance> rows, final int memberCount) {
        return GroupAttendanceAnswersDto.builder().members(AttendanceMembersDto.builder()
                .presentMemberIds(rows.stream().filter(x -> x.getParticipantId() != null || x.getGroupMemberId() != null)
                        .map(x -> x.getParticipantId() != null ? x.getParticipantId() : x.getGroupMemberId()).toList())
                .addedNames(rows.stream().filter(x -> x.getAttendeeName() != null).map(ActivityAttendance::getAttendeeName).toList())
                .totalMembers(memberCount).build()).build();
    }

    public <T> GroupActivityRecordDto<T> toRecord(final int id, final String formCode, final String clientId,
                                                 final T answers, final List<DocumentResponseDto> documents,
                                                 final com.egroup.creawmerl.shared.model.BaseEntity row,
                                                 final AuditLogResponseDto creation) {
        return GroupActivityRecordDto.<T>builder().id(id).formCode(formCode).clientId(clientId).answers(answers)
                .documents(documents.stream().map(this::toDocument).toList())
                .occurredAt(row.getCreatedAt()).createdAt(row.getCreatedAt())
                .recordedBy(RecordedByDto.from(creation)).build();
    }

    public <T> GroupActivityResultDto<T> toResult(final GroupActivityRecordDto<T> record, final boolean created) {
        return GroupActivityResultDto.<T>builder().record(record).created(created).build();
    }

    private GroupActivityDocumentDto toDocument(final DocumentResponseDto dto) {
        return GroupActivityDocumentDto.builder().id(dto.getId()).documentType(dto.getDocumentType())
                .pages(dto.getPageCount()).deferred(dto.isDeferred())
                .status(dto.getVerificationStatus().name()).build();
    }

    private static ActivitySession newSession(final ProgrammeGroup group, final String clientId) {
        var row = new ActivitySession();
        row.setPillarId(group.getPillarId());
        row.setGroupId(group.getId());
        row.setClientId(clientId);
        return row;
    }

    private static void applyFacilitator(final ActivitySession row, final SessionFacilitatorDto facilitator) {
        switch (facilitator.getType()) {
            case "USER" -> row.setFacilitatorUserId(facilitator.getId());
            case "PROFESSIONAL" -> row.setFacilitatorProfessionalId(facilitator.getId());
            case "OTHER" -> row.setNotes("Facilitator: " + facilitator.getName().trim());
            default -> {
                // SessionFacilitatorDto's @Pattern lets only the three types through, so this is the two drifting apart.
                log.error("[PROGRAMME][GroupSession] facilitator type passed validation but has no mapping: type={}, groupId={}",
                        facilitator.getType(), row.getGroupId());
                throw new IllegalArgumentException("Unsupported facilitator type.");
            }
        }
    }

    private static SessionFacilitatorDto toFacilitator(final ActivitySession row, final String name) {
        if (row.getFacilitatorUserId() != null) {
            return SessionFacilitatorDto.builder().type("USER").id(row.getFacilitatorUserId()).name(name).build();
        }
        if (row.getFacilitatorProfessionalId() != null) {
            return SessionFacilitatorDto.builder().type("PROFESSIONAL").id(row.getFacilitatorProfessionalId()).name(name).build();
        }
        String other = row.getNotes() != null && row.getNotes().startsWith("Facilitator: ")
                ? row.getNotes().substring("Facilitator: ".length()) : null;
        return SessionFacilitatorDto.builder().type("OTHER").name(other).build();
    }

}

package com.egroup.creawmerl.platform.programmes.mapper;

import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.model.ActivitySession;
import org.springframework.stereotype.Component;
import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

@Component
public class ActivitySessionMapper {
    public ActivitySession toNewSession(final int pillarId, final CreateActivitySessionDto dto) {
        var row = new ActivitySession();
        row.setPillarId(pillarId);
        row.setEnrollmentId(dto.getEnrollmentId());
        row.setActivityTypeId(dto.getActivityTypeId());
        row.setActivityTopicId(dto.getActivityTopicId());
        row.setSessionDate(dto.getSessionDate());
        row.setVenue(trimToNull(dto.getVenue()));
        row.setContentSummary(trimToNull(dto.getTopic()));
        row.setFacilitatorUserId(dto.getFacilitatorUserId());
        row.setFacilitatorProfessionalId(dto.getFacilitatorProfessionalId());
        row.setNotes(trimToNull(dto.getNotes()));
        return row;
    }

    public void apply(final ActivitySession row, final UpdateActivitySessionDto dto) {
        if (dto.getActivityTypeId() != null) row.setActivityTypeId(dto.getActivityTypeId());
        if (dto.getActivityTopicId() != null) row.setActivityTopicId(dto.getActivityTopicId());
        if (dto.getSessionDate() != null) row.setSessionDate(dto.getSessionDate());
        if (dto.getVenue() != null) row.setVenue(trimToNull(dto.getVenue()));
        if (dto.getTopic() != null) row.setContentSummary(trimToNull(dto.getTopic()));
        if (dto.getNotes() != null) row.setNotes(trimToNull(dto.getNotes()));
        if (dto.getFacilitatorUserId() != null || dto.getFacilitatorProfessionalId() != null) {
            row.setFacilitatorUserId(dto.getFacilitatorUserId());
            row.setFacilitatorProfessionalId(dto.getFacilitatorProfessionalId());
        }
    }

    public ActivitySessionResponseDto toDto(final ActivitySession row, final String typeName, final String topicName,
                                            final String facilitatorName, final long attendeeCount) {
        return ActivitySessionResponseDto.builder().id(row.getId()).pillarId(row.getPillarId())
                .enrollmentId(row.getEnrollmentId()).groupId(row.getGroupId())
                .activityTypeId(row.getActivityTypeId()).activityTypeName(typeName)
                .activityTopicId(row.getActivityTopicId()).activityTopicName(topicName)
                .topic(row.getContentSummary()).sessionDate(row.getSessionDate()).venue(row.getVenue())
                .facilitatorUserId(row.getFacilitatorUserId()).facilitatorProfessionalId(row.getFacilitatorProfessionalId())
                .facilitatorName(facilitatorName).facilitatorKind(row.getFacilitatorUserId() != null ? "STAFF"
                        : row.getFacilitatorProfessionalId() != null ? "PROFESSIONAL" : null)
                .notes(row.getNotes()).trainingModuleCode(row.getTrainingModuleCode()).trainingTopicCode(row.getTrainingTopicCode())
                .durationCode(row.getDurationCode()).referralsMade(row.getReferralsMade()).attendeeCount(attendeeCount)
                .status(row.getStatus()).statusDescription(row.getStatusDescription()).deleted(row.isDeleted())
                .createdAt(row.getCreatedAt()).updatedAt(row.getUpdatedAt()).build();
    }

}

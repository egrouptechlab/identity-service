package com.egroup.creawmerl.pillars.wee.mapper;

import com.egroup.creawmerl.pillars.wee.dto.CreateTrainingEnrollmentDto;
import com.egroup.creawmerl.pillars.wee.dto.RecentTrainingDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingEnrollmentResponseDto;
import com.egroup.creawmerl.pillars.wee.model.TrainingEnrollment;
import org.springframework.stereotype.Component;

import java.util.Locale;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/** Maps WEE training placement requests and rows. */
@Component
public class TrainingEnrollmentMapper {

    public TrainingEnrollment toNewPlacement(final CreateTrainingEnrollmentDto dto, final int enrollmentId) {
        TrainingEnrollment placement = new TrainingEnrollment();
        placement.setEnrollmentId(enrollmentId);
        placement.setPathway(normalizePathway(dto.getPathway()));
        placement.setPartnerInstitutionId(dto.getPartnerInstitutionId());
        placement.setTrainerProfessionalId(dto.getTrainerProfessionalId());
        placement.setCourseName(trimToNull(dto.getCourseName()));
        placement.setStartDate(dto.getStartDate());
        placement.setCompletionDate(dto.getCompletionDate());
        placement.setTrainingStatus(normalizeTrainingStatus(dto.getTrainingStatus()));
        placement.setCurrentWorkStatus(trimToNull(dto.getCurrentWorkStatus()));
        placement.setWorkstation(trimToNull(dto.getWorkstation()));
        return placement;
    }

    public TrainingEnrollmentResponseDto toDto(final TrainingEnrollment placement) {
        return toDto(placement, placement.getInstitutionName());
    }

    public TrainingEnrollmentResponseDto toDto(final TrainingEnrollment placement, final String institutionName) {
        return TrainingEnrollmentResponseDto.builder()
                .id(placement.getId())
                .createdAt(placement.getCreatedAt())
                .updatedAt(placement.getUpdatedAt())
                .status(placement.getStatus())
                .statusDescription(placement.getStatusDescription())
                .enrollmentId(placement.getEnrollmentId())
                .pathway(placement.getPathway())
                .partnerInstitutionId(placement.getPartnerInstitutionId())
                .trainerProfessionalId(placement.getTrainerProfessionalId())
                .courseName(placement.getCourseName())
                .startDate(placement.getStartDate())
                .completionDate(placement.getCompletionDate())
                .trainingStatus(placement.getTrainingStatus())
                .currentWorkStatus(placement.getCurrentWorkStatus())
                .workstation(placement.getWorkstation())
                .institutionName(institutionName)
                .build();
    }

    public static String normalizePathway(final String pathway) {
        return pathway == null ? null : pathway.trim().toLowerCase(Locale.ROOT);
    }

    public static String normalizeTrainingStatus(final String trainingStatus) {
        return trainingStatus == null ? null : trainingStatus.trim().toLowerCase(Locale.ROOT);
    }

    /** A placement for the channels' rating flow: the course, or the host when there's no course name. */
    public RecentTrainingDto toRecentDto(final TrainingEnrollment placement) {
        String course = placement.getCourseName() != null ? placement.getCourseName() : placement.getInstitutionName();
        return new RecentTrainingDto(placement.getId(), placement.getEnrollmentId(), course, placement.getStartDate(),
                placement.getTrainingStatus());
    }
}

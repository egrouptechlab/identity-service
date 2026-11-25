package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.shared.dto.FiltersDto;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;
import java.beans.ConstructorProperties;

import java.util.Locale;

/** WEE training placement list filters. */
@Getter
@Setter
public class TrainingEnrollmentFiltersDto extends FiltersDto {
    @Positive private Integer enrollmentId;
    private String trainingStatus;

    @ConstructorProperties({"page", "pageSize", "search", "status", "enrollmentId", "trainingStatus"})
    public TrainingEnrollmentFiltersDto(final Integer page, final Integer pageSize, final String search, final String status,
                                        final Integer enrollmentId, final String trainingStatus) {
        super(page, pageSize, search, status);
        this.enrollmentId = enrollmentId;
        setTrainingStatus(trainingStatus);
    }

    public void setTrainingStatus(final String trainingStatus) {
        this.trainingStatus = trainingStatus == null || trainingStatus.isBlank() ? null : trainingStatus.trim().toLowerCase(Locale.ROOT);
    }
}

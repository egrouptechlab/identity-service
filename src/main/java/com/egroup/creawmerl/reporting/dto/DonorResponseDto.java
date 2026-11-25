package com.egroup.creawmerl.reporting.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Builder
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DonorResponseDto {

    private Integer id;
    private Instant createdAt;
    private Instant updatedAt;
    private String status;
    private String statusDescription;

    @JsonProperty("isDeleted")
    private boolean deleted;

    private String name;
    private String notes;
    private long projectsCount;
    private long activeProjectsCount;
    private BigDecimal awardedTotal;
    private List<ProjectResponseDto> projects;

    @JsonProperty("is_deleted")
    public boolean legacyDeleted() { return deleted; }

    @JsonProperty("created_at")
    public Instant legacyCreatedAt() { return createdAt; }

    @JsonProperty("updated_at")
    public Instant legacyUpdatedAt() { return updatedAt; }

    @JsonProperty("status_description")
    public String legacyStatusDescription() { return statusDescription; }
}

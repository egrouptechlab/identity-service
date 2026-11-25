package com.egroup.creawmerl.platform.projects.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.Instant;

@Builder
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProjectSnapshotDto {

    private Integer id;
    private Integer pillarId;
    private String name;
    private Integer donorId;
    private LocalDate startDate;
    private LocalDate endDate;
    private String status;
    private String notes;
    private Instant createdAt;
    private Instant updatedAt;
    private String statusDescription;
    private boolean deleted;

    public boolean isActive() {
        return !deleted && "ACTIVE".equals(status);
    }
}

package com.egroup.creawmerl.reporting.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ReportCatalogDto {

    private List<ProjectCatalogItemDto> projects;
    private List<PillarCatalogItemDto> pillars;
    private List<ReportOwnerCatalogItemDto> owners;
    private List<ReportAwardCatalogItemDto> awards;
}

package com.egroup.creawmerl.reporting.service.donor;

import com.egroup.creawmerl.reporting.dto.DonorResponseDto;
import com.egroup.creawmerl.reporting.dto.ProjectResponseDto;
import com.egroup.creawmerl.reporting.mapper.DonorMapper;
import com.egroup.creawmerl.reporting.service.project.ProjectReadService;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Adapts the owning donor service and derives totals only from the caller's visible projects. */
@Service("reportingDonorQueryService")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DonorQueryService {

    private final com.egroup.creawmerl.platform.projects.service.DonorService referenceDonors;
    private final DonorMapper donorMapper;
    private final ProjectReadService projectReadService;

    public PaginatedResponseDto<DonorResponseDto> listDonors(final LookupFiltersDto filters) {
        var page = referenceDonors.listDonors(filters);
        var projectsByDonor = projectReadService.listProjectsForDonors(
                page.items().stream().map(com.egroup.creawmerl.platform.projects.dto.DonorResponseDto::getId).toList());
        List<DonorResponseDto> items = page.items().stream()
                .map(donor -> donorMapper.toDto(donor, projectsByDonor.getOrDefault(donor.getId(), List.of()), false))
                .toList();
        return new PaginatedResponseDto<>(items, page.page(), page.pageSize(), page.totalItems(), page.totalPages());
    }

    public DonorResponseDto getDonor(final Integer id, final boolean includeProjects) {
        var donor = referenceDonors.getDonor(id);
        List<ProjectResponseDto> projects = projectReadService.listProjectsForDonor(id);
        return donorMapper.toDto(donor, projects, includeProjects);
    }
}

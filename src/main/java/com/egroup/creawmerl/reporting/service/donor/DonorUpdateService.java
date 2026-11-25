package com.egroup.creawmerl.reporting.service.donor;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.projects.dto.CreateDonorDto;
import com.egroup.creawmerl.platform.projects.dto.UpdateDonorDto;
import com.egroup.creawmerl.reporting.dto.DonorResponseDto;
import com.egroup.creawmerl.reporting.dto.ProjectResponseDto;
import com.egroup.creawmerl.reporting.mapper.DonorMapper;
import com.egroup.creawmerl.reporting.service.project.ProjectReadService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service("reportingDonorUpdateService")
@RequiredArgsConstructor
@Transactional
public class DonorUpdateService {

    private final com.egroup.creawmerl.platform.projects.service.DonorService referenceDonors;
    private final ProjectReadService projectReadService;
    private final DonorMapper donorMapper;

    @Auditable
    public DonorResponseDto createDonor(final CreateDonorDto request) {
        var donor = referenceDonors.createDonor(request);
        return donorMapper.toDto(donor, List.of(), false);
    }

    @Auditable(payloadIndex = 1)
    public DonorResponseDto updateDonor(final Integer id, final UpdateDonorDto request) {
        var donor = referenceDonors.updateDonor(id, request);
        List<ProjectResponseDto> projects = projectReadService.listProjectsForDonor(id);
        return donorMapper.toDto(donor, projects, false);
    }

    @Auditable(payloadIndex = -1)
    public DonorResponseDto deleteDonor(final Integer id) {
        return donorMapper.toDto(referenceDonors.deleteDonor(id), projectReadService.listProjectsForDonor(id), false);
    }

    @Auditable(payloadIndex = -1)
    public DonorResponseDto restoreDonor(final Integer id) {
        return donorMapper.toDto(referenceDonors.restoreDonor(id), projectReadService.listProjectsForDonor(id), false);
    }
}

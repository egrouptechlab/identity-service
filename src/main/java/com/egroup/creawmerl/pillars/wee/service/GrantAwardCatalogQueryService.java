package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.GrantAwardCatalogSnapshotDto;
import com.egroup.creawmerl.pillars.wee.repository.WeeGrantAwardRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GrantAwardCatalogQueryService {

    private final WeeGrantAwardRepository awardRepository;

    public List<GrantAwardCatalogSnapshotDto> listReportableAwards(final List<Integer> projectIds) {
        if (projectIds == null || projectIds.isEmpty()) return List.of();
        return awardRepository.findReportableAwards(List.copyOf(projectIds)).stream()
                .map(row -> new GrantAwardCatalogSnapshotDto(row.get("id", Integer.class),
                        row.get("applicationId", Integer.class), row.get("projectId", Integer.class)))
                .toList();
    }
}

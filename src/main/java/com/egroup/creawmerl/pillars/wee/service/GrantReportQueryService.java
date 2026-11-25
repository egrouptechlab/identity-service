package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.GrantReportSnapshotDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.pillars.wee.repository.GrantReportRepository;
import com.egroup.creawmerl.pillars.wee.mapper.GrantReportMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GrantReportQueryService {

    private final GrantReportRepository grantReportRepository;
    private final GrantReportMapper grantReportMapper;

    public List<GrantReportSnapshotDto> listCalendarSnapshots(final List<Integer> projectIds) {
        if (projectIds == null) return grantReportRepository.findCalendarSnapshots().stream()
                .map(grantReportMapper::toSnapshot).toList();
        if (projectIds.isEmpty()) return List.of();
        return grantReportRepository.findCalendarSnapshotsForProjects(List.copyOf(projectIds)).stream()
                .map(grantReportMapper::toSnapshot).toList();
    }

    public GrantReportSnapshotDto getCalendarSnapshot(final Integer reportId) {
        return grantReportRepository.findCalendarSnapshotById(reportId)
                .map(grantReportMapper::toSnapshot)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }
}

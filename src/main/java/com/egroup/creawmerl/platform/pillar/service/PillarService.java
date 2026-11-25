package com.egroup.creawmerl.platform.pillar.service;

import com.egroup.creawmerl.platform.pillar.dto.PillarSummaryDto;
import com.egroup.creawmerl.platform.pillar.mapper.PillarMapper;
import com.egroup.creawmerl.platform.pillar.model.Pillar;
import com.egroup.creawmerl.platform.pillar.repository.PillarRepository;
import com.egroup.creawmerl.platform.usermanagement.dto.PillarOptionResponseDto;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarDirectory;
import com.egroup.creawmerl.shared.security.PillarIdResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Read access to pillar metadata and active workflow choices for other modules. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PillarService implements PillarDirectory, PillarIdResolver {

    private final PillarRepository pillarRepository;
    private final PillarMapper pillarMapper;

    public Set<Integer> findActivePillarIds() {
        return listActivePillars().stream().map(Pillar::getId).collect(Collectors.toSet());
    }

    @Override
    public boolean isActive(final Integer pillarId) {
        return pillarId != null && pillarRepository.findById(pillarId).map(Pillar::isActive).orElse(false);
    }

    @Override
    public Map<Integer, String> findNamesById() {
        return pillarRepository.findAll().stream().collect(Collectors.toMap(Pillar::getId, Pillar::getName));
    }

    @Override
    public List<PillarOptionResponseDto> listActivePillarOptions() {
        return listActivePillars().stream().map(pillarMapper::toOptionDto).toList();
    }

    /** Every pillar that isn't deleted, retired ones included, in id order. */
    public List<PillarSummaryDto> listPillars() {
        return pillarRepository.findByDeletedFalseOrderById().stream().map(pillarMapper::toSummaryDto).toList();
    }

    /** The code of every pillar that isn't deleted, retired ones included, by id. */
    public Map<Integer, String> findCodesById() {
        return pillarRepository.findByDeletedFalseOrderById().stream().collect(Collectors.toMap(Pillar::getId, Pillar::getCode));
    }

    public Map<Integer, Integer> findLeadUserIdsById() {
        return pillarRepository.findByDeletedFalseOrderById().stream()
                .filter(pillar -> pillar.getLeadUserId() != null)
                .collect(Collectors.toMap(Pillar::getId, Pillar::getLeadUserId));
    }

    public List<PillarSummaryDto> listActivePillarSummaries() {
        return listActivePillars().stream().map(pillarMapper::toSummaryDto).toList();
    }

    /** The id of the active pillar a route names by code ({@code vawg}, ignoring case) or by id. */
    @Override
    public Optional<Integer> findActivePillarId(final String codeOrId) {
        Optional<Pillar> pillar = codeOrId.chars().allMatch(Character::isDigit) && !codeOrId.isEmpty()
                ? pillarRepository.findById(Integer.valueOf(codeOrId))
                : pillarRepository.findByCodeIgnoreCase(codeOrId);
        return pillar.filter(Pillar::isActive).map(Pillar::getId);
    }

    /** Active pillars only. */
    private List<Pillar> listActivePillars() {
        return pillarRepository.findAll().stream()
                .filter(Pillar::isActive)
                .sorted(Comparator.comparing(Pillar::getId))
                .toList();
    }
}

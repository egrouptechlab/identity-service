package com.egroup.creawmerl.platform.location.service;

import com.egroup.creawmerl.platform.location.dto.CountyNodeResponseDto;
import com.egroup.creawmerl.platform.location.dto.SubCountyNodeResponseDto;
import com.egroup.creawmerl.platform.location.dto.WardPlaceDto;
import com.egroup.creawmerl.platform.location.mapper.CountyMapper;
import com.egroup.creawmerl.platform.location.mapper.SubCountyMapper;
import com.egroup.creawmerl.platform.location.mapper.WardMapper;
import com.egroup.creawmerl.platform.location.model.County;
import com.egroup.creawmerl.platform.location.model.SubCounty;
import com.egroup.creawmerl.platform.location.model.Ward;
import com.egroup.creawmerl.platform.location.repository.CountyRepository;
import com.egroup.creawmerl.platform.location.repository.SubCountyRepository;
import com.egroup.creawmerl.platform.location.repository.WardRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Read access to counties, sub-counties and wards for other modules. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LocationService {

    private final CountyRepository countyRepository;
    private final SubCountyRepository subCountyRepository;
    private final WardRepository wardRepository;
    private final CountyMapper countyMapper;
    private final SubCountyMapper subCountyMapper;
    private final WardMapper wardMapper;

    /**
     * The location tree for {@code /references}: county → sub-county → ward, by name. Retired rows are kept; a child
     * whose parent is deleted is left out with it.
     */
    public List<CountyNodeResponseDto> listLocationTree() {
        Map<Integer, List<Ward>> wardsBySubCounty = wardRepository.findByDeletedFalseOrderByName().stream()
                .collect(Collectors.groupingBy(Ward::getSubCountyId));
        Map<Integer, List<SubCountyNodeResponseDto>> subCountiesByCounty = subCountyRepository.findByDeletedFalseOrderByName().stream()
                .collect(Collectors.groupingBy(SubCounty::getCountyId, LinkedHashMap::new, Collectors.mapping(
                        subCounty -> subCountyMapper.toNodeDto(subCounty, wardsBySubCounty.getOrDefault(subCounty.getId(), List.of()).stream()
                                .map(wardMapper::toNodeDto).toList()),
                        Collectors.toList())));
        return countyRepository.findByDeletedFalseOrderByName().stream()
                .map(county -> countyMapper.toNodeDto(county, subCountiesByCounty.getOrDefault(county.getId(), List.of())))
                .toList();
    }

    /** Whether {@code countyId} names an active county. */
    public boolean isCountyActive(final Integer countyId) {
        return countyId != null && countyRepository.findById(countyId).map(County::isActive).orElse(false);
    }

    /** Whether {@code wardId} names an active ward. */
    public boolean isWardActive(final Integer wardId) {
        return wardId != null && wardRepository.findById(wardId).map(Ward::isActive).orElse(false);
    }

    /** Each ward's name and its county, by ward id, retired ones included, so old rows still show their place. */
    public Map<Integer, WardPlaceDto> findWardPlaces(final Collection<Integer> wardIds) {
        List<Ward> wards = wardRepository.findAllById(wardIds);
        Map<Integer, SubCounty> subCounties = subCountyRepository.findAllById(wards.stream().map(Ward::getSubCountyId).distinct().toList())
                .stream().collect(Collectors.toMap(SubCounty::getId, Function.identity()));
        Map<Integer, String> countyNames = findCountyNames(subCounties.values().stream().map(SubCounty::getCountyId).distinct().toList());
        return wards.stream().collect(Collectors.toMap(Ward::getId, ward -> {
            Integer countyId = subCounties.get(ward.getSubCountyId()).getCountyId();
            return new WardPlaceDto(ward.getId(), ward.getName(), countyId, countyNames.get(countyId));
        }));
    }

    /**
     * The ids of the wards inside an area, for the location filter (portal contract, Location filter):
     * every given level must match. {@code null} when no level is given, meaning "anywhere".
     */
    public Set<Integer> findWardIdsWithin(final Integer countyId, final Integer subCountyId, final Integer wardId) {
        if (countyId == null && subCountyId == null && wardId == null) {
            return null;
        }
        Map<Integer, Integer> countyBySubCounty = subCountyRepository.findAll().stream()
                .collect(Collectors.toMap(SubCounty::getId, SubCounty::getCountyId));
        return wardRepository.findAll().stream()
                .filter(ward -> wardId == null || ward.getId().equals(wardId))
                .filter(ward -> subCountyId == null || ward.getSubCountyId().equals(subCountyId))
                .filter(ward -> countyId == null || Objects.equals(countyBySubCounty.get(ward.getSubCountyId()), countyId))
                .map(Ward::getId)
                .collect(Collectors.toSet());
    }

    /** The names of these counties by id, retired ones included, so old rows still show a label. */
    public Map<Integer, String> findCountyNames(final Collection<Integer> countyIds) {
        return countyRepository.findAllById(countyIds).stream().collect(Collectors.toMap(County::getId, County::getName));
    }
}

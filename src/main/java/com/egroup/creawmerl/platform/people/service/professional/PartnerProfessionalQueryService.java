package com.egroup.creawmerl.platform.people.service.professional;

import com.egroup.creawmerl.platform.people.dto.PartnerProfessionalResponseDto;
import com.egroup.creawmerl.platform.people.dto.PartnerProfessionalFiltersDto;
import com.egroup.creawmerl.platform.people.mapper.PartnerProfessionalMapper;
import com.egroup.creawmerl.platform.people.model.PartnerProfessional;
import com.egroup.creawmerl.platform.people.model.PartnerInstitution;
import com.egroup.creawmerl.platform.people.model.PartnerProfessionService;
import com.egroup.creawmerl.platform.people.repository.PartnerProfessionalRepository;
import com.egroup.creawmerl.platform.people.repository.PartnerInstitutionRepository;
import com.egroup.creawmerl.platform.people.repository.PartnerProfessionServiceRepository;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.egroup.creawmerl.shared.lookup.LookupRules.linkedIds;

/**
 * The professional directory's reads under {@code /admin/professionals} (portal contract, Partner
 * professionals). Each row carries its institution's name and its
 * service codes.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PartnerProfessionalQueryService {

    private final PartnerProfessionalRepository professionalRepository;
    private final PartnerProfessionServiceRepository serviceRepository;
    private final PartnerInstitutionRepository institutionRepository;
    private final PartnerProfessionalMapper professionalMapper;

    /** A page of professionals that aren't deleted. Access is gated by the route permissions. */
    public PaginatedResponseDto<PartnerProfessionalResponseDto> listProfessionals(final PartnerProfessionalFiltersDto filters) {
        Page<PartnerProfessional> page = professionalRepository.findWithFilters(filters, filters.toPageable());
        Map<Integer, String> institutionNames = institutionRepository.findAllById(linkedIds(page, PartnerProfessional::getAffiliatedInstitutionId)).stream()
                .collect(Collectors.toMap(PartnerInstitution::getId, PartnerInstitution::getName));
        Map<Integer, List<String>> servicesByProfessional = findServiceCodes(page.getContent().stream().map(PartnerProfessional::getId).toList());
        return PaginatedResponseDto.from(page, professional -> professionalMapper.toDto(professional, institutionNames.get(professional.getAffiliatedInstitutionId()),
                servicesByProfessional.getOrDefault(professional.getId(), List.of())));
    }

    /** One professional; 404 when missing or deleted. */
    public PartnerProfessionalResponseDto getProfessional(final int professionalId) {
        PartnerProfessional professional = professionalRepository.findById(professionalId).filter(found -> !found.isDeleted())
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        return toDto(professional);
    }

    /** Full names by professional id, retired and deleted ones included, so old records still show them; no permission needed. */
    public Map<Integer, String> findNames(final Collection<Integer> professionalIds) {
        return professionalRepository.findAllById(professionalIds).stream().collect(Collectors.toMap(PartnerProfessional::getId, PartnerProfessional::getFullName));
    }

    /** One professional as the directory shows it; also what a write returns. */
    PartnerProfessionalResponseDto toDto(final PartnerProfessional professional) {
        String institutionName = professional.getAffiliatedInstitutionId() == null ? null
                : institutionRepository.findById(professional.getAffiliatedInstitutionId()).map(PartnerInstitution::getName).orElse(null);
        return professionalMapper.toDto(professional, institutionName, findServiceCodes(List.of(professional.getId())).getOrDefault(professional.getId(), List.of()));
    }

    /** The active service codes of each professional, by professional id. */
    private Map<Integer, List<String>> findServiceCodes(final List<Integer> professionalIds) {
        return serviceRepository.findByProfessionalIdInAndDeletedFalse(professionalIds).stream()
                .filter(PartnerProfessionService::isActive)
                .collect(Collectors.groupingBy(PartnerProfessionService::getProfessionalId, Collectors.mapping(PartnerProfessionService::getServiceCode, Collectors.toList())));
    }
}

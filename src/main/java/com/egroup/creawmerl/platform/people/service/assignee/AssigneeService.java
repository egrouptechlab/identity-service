package com.egroup.creawmerl.platform.people.service.assignee;

import com.egroup.creawmerl.platform.people.dto.AssigneeResponseDto;
import com.egroup.creawmerl.platform.people.dto.AssigneeFiltersDto;
import com.egroup.creawmerl.platform.people.mapper.AssigneeMapper;
import com.egroup.creawmerl.platform.people.model.PartnerProfessional;
import com.egroup.creawmerl.platform.people.model.PartnerInstitution;
import com.egroup.creawmerl.platform.people.model.PersonKind;
import com.egroup.creawmerl.platform.people.model.AssigneeRole;
import com.egroup.creawmerl.platform.people.model.PartnerProfessionService;
import com.egroup.creawmerl.platform.people.model.ProfessionType;
import com.egroup.creawmerl.platform.people.repository.PartnerProfessionalRepository;
import com.egroup.creawmerl.platform.people.repository.PartnerInstitutionRepository;
import com.egroup.creawmerl.platform.people.repository.PartnerProfessionServiceRepository;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.dto.StaffMemberDto;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Decides who a record can be assigned to in each {@link AssigneeRole}: lists them for the forms, and
 * checks the person a form sends back. A list holds active staff first, then active partner
 * professionals, each by name, with names only, never contact details.
 *
 * <table>
 *     <tr><th>Role</th><th>Staff service assignment (and RECORD_READ in the pillar)</th><th>Professionals</th></tr>
 *     <tr><td>facilitators</td><td>{@code FACILITATION}, {@code TRAINING}</td><td>every active professional</td></tr>
 *     <tr><td>trainers</td><td>{@code TRAINING}</td><td>{@code TRAINER}</td></tr>
 *     <tr><td>counsellors</td><td>{@code COUNSELLING}</td><td>{@code COUNSELLOR}</td></tr>
 *     <tr><td>advocates</td><td>{@code LEGAL}</td><td>{@code ADVOCATE}, or a {@code LEGAL} service</td></tr>
 *     <tr><td>mediators</td><td>{@code MEDIATION}</td><td>a {@code MEDIATION} service</td></tr>
 * </table>
 *
 * Record modules call {@link #requireAssignable} on every write that names a person.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AssigneeService {

    private final PartnerProfessionalRepository professionalRepository;
    private final PartnerProfessionServiceRepository serviceRepository;
    private final PartnerInstitutionRepository institutionRepository;
    private final UserDirectoryService userDirectoryService;
    private final PillarService pillarService;
    private final AssigneeMapper assigneeMapper;

    /**
     * A page of the people who can be assigned in {@code role} at the active pillar named by code or id.
     */
    public PaginatedResponseDto<AssigneeResponseDto> listAssignees(final String pillar, final AssigneeRole role, final AssigneeFiltersDto filters) {
        int pillarId = pillarService.findActivePillarId(pillar).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        return PaginatedResponseDto.of(findAssignees(role, pillarId, filters.getSearch()), filters.getPage(), filters.getPageSize());
    }

    /** Refuses (422 on {@code field}) a person who isn't in the role's list at the pillar, so a record can't name anyone else. */
    public void requireAssignable(final String field, final int pillarId, final AssigneeRole role, final PersonKind kind, final int personId) {
        boolean assignable = findAssignees(role, pillarId, null).stream()
                .anyMatch(person -> person.kind() == kind && person.id() == personId);
        if (!assignable) {
            throw ValidationException.field(field, "Choose someone from the list.");
        }
    }

    /** Staff first, then professionals, each by name. */
    private List<AssigneeResponseDto> findAssignees(final AssigneeRole role, final int pillarId, final String search) {
        List<AssigneeResponseDto> people = new ArrayList<>();
        for (StaffMemberDto staffMember : userDirectoryService.listActiveServiceProviders(role.getStaffServices(), pillarId, search)) {
            people.add(assigneeMapper.toDto(staffMember));
        }
        List<PartnerProfessional> professionals = findProfessionals(role, search);
        Map<Integer, String> institutionNames = findInstitutionNames(professionals);
        for (PartnerProfessional professional : professionals) {
            people.add(assigneeMapper.toDto(professional, institutionNames.get(professional.getAffiliatedInstitutionId())));
        }
        return people;
    }

    /** The active professionals who can be assigned in the role, by name. */
    private List<PartnerProfessional> findProfessionals(final AssigneeRole role, final String search) {
        String pattern = search == null ? null : "%" + search.toLowerCase(Locale.ROOT) + "%";
        List<PartnerProfessional> active = professionalRepository.findActiveByName(pattern);
        Map<Integer, Set<String>> servicesByProfessional = findServiceCodes(active);
        return active.stream()
                .filter(professional -> isAssignable(role, professional, servicesByProfessional.getOrDefault(professional.getId(), Set.of())))
                .sorted(Comparator.comparing(PartnerProfessional::getFullName))
                .toList();
    }

    /** Whether the professional can be assigned in the role, from their type and the services they offer. */
    private static boolean isAssignable(final AssigneeRole role, final PartnerProfessional professional, final Set<String> serviceCodes) {
        ProfessionType type = professional.getProfessionType();
        return switch (role) {
            case FACILITATOR -> true;
            case TRAINER -> type == ProfessionType.TRAINER;
            case COUNSELLOR -> type == ProfessionType.COUNSELLOR;
            case ADVOCATE -> type == ProfessionType.ADVOCATE || serviceCodes.contains(PartnerProfessionService.LEGAL);
            case MEDIATOR -> serviceCodes.contains(PartnerProfessionService.MEDIATION);
        };
    }

    /** Each professional's active service codes, by professional id. */
    private Map<Integer, Set<String>> findServiceCodes(final List<PartnerProfessional> professionals) {
        List<Integer> ids = professionals.stream().map(PartnerProfessional::getId).toList();
        return serviceRepository.findByProfessionalIdInAndDeletedFalse(ids).stream()
                .filter(PartnerProfessionService::isActive)
                .collect(Collectors.groupingBy(PartnerProfessionService::getProfessionalId,
                        Collectors.mapping(PartnerProfessionService::getServiceCode, Collectors.toSet())));
    }

    /** The names of the professionals' institutions, by institution id. */
    private Map<Integer, String> findInstitutionNames(final List<PartnerProfessional> professionals) {
        List<Integer> ids = professionals.stream().map(PartnerProfessional::getAffiliatedInstitutionId).filter(Objects::nonNull).distinct().toList();
        return institutionRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(PartnerInstitution::getId, PartnerInstitution::getName));
    }
}

package com.egroup.creawmerl.platform.people.service.assignee;

import com.egroup.creawmerl.platform.people.dto.AssigneeResponseDto;
import com.egroup.creawmerl.platform.people.dto.AssigneeFiltersDto;
import com.egroup.creawmerl.platform.people.mapper.AssigneeMapper;
import com.egroup.creawmerl.platform.people.model.PartnerProfessional;
import com.egroup.creawmerl.platform.people.model.PersonKind;
import com.egroup.creawmerl.platform.people.model.AssigneeRole;
import com.egroup.creawmerl.platform.people.model.PartnerProfessionService;
import com.egroup.creawmerl.platform.people.model.ProfessionType;
import com.egroup.creawmerl.platform.people.repository.PartnerProfessionalRepository;
import com.egroup.creawmerl.platform.people.repository.PartnerInstitutionRepository;
import com.egroup.creawmerl.platform.people.repository.PartnerProfessionServiceRepository;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.platform.usermanagement.dto.StaffMemberDto;
import com.egroup.creawmerl.platform.usermanagement.model.StaffServiceCode;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;

import static com.egroup.creawmerl.support.LookupRows.institution;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("AssigneeService: /pillars/:pillar/assignees/:role")
class AssigneeServiceTest {

    private static final int VAWG = 1;
    private static final AssigneeFiltersDto ALL = new AssigneeFiltersDto(null, null, null);

    @Mock
    private PartnerProfessionalRepository professionalRepository;
    @Mock
    private PartnerProfessionServiceRepository serviceRepository;
    @Mock
    private PartnerInstitutionRepository institutionRepository;
    @Mock
    private UserDirectoryService userDirectoryService;
    @Mock
    private PillarService pillarService;
    @Spy
    private AssigneeMapper assigneeMapper;
    @InjectMocks
    private AssigneeService service;

    private static PartnerProfessional professional(final int id, final String first, final ProfessionType type, final Integer institutionId) {
        PartnerProfessional professional = new PartnerProfessional();
        professional.setId(id);
        professional.setFirstName(first);
        professional.setLastName("Otieno");
        professional.setProfessionType(type);
        professional.setAffiliatedInstitutionId(institutionId);
        professional.setPhoneNumber("0711 000 000");
        return professional;
    }

    private static PartnerProfessionService service(final int professionalId, final String code) {
        PartnerProfessionService service = new PartnerProfessionService();
        service.setProfessionalId(professionalId);
        service.setServiceCode(code);
        return service;
    }

    @BeforeEach
    void directory() {
        when(pillarService.findActivePillarId("vawg")).thenReturn(Optional.of(VAWG));
        when(pillarService.findActivePillarId("1")).thenReturn(Optional.of(VAWG));
        when(professionalRepository.findActiveByName(any())).thenReturn(List.of(
                professional(1, "Faith", ProfessionType.COUNSELLOR, 3),
                professional(2, "Judy", ProfessionType.ADVOCATE, null),
                professional(3, "James", ProfessionType.TRAINER, null),
                professional(4, "Joseph", ProfessionType.MEDIATOR, null),
                professional(5, "Brian", ProfessionType.OTHER, null)));
        when(serviceRepository.findByProfessionalIdInAndDeletedFalse(anyList())).thenReturn(List.of(service(4, PartnerProfessionService.MEDIATION), service(5, PartnerProfessionService.LEGAL)));
        when(institutionRepository.findAllById(any())).thenReturn(List.of(institution(3, 1, "Nairobi Women's Hospital")));
        when(userDirectoryService.listActiveServiceProviders(AssigneeRole.FACILITATOR.getStaffServices(), VAWG, null))
                .thenReturn(List.of(new StaffMemberDto(12, "Mercy Chebet", "Psychosocial counsellor"), new StaffMemberDto(13, "Paul Kip", null)));
        when(userDirectoryService.listActiveServiceProviders(List.of(StaffServiceCode.COUNSELLING), VAWG, null))
                .thenReturn(List.of(new StaffMemberDto(12, "Mercy Chebet", "Psychosocial counsellor")));
    }

    private List<AssigneeResponseDto> list(final AssigneeRole role) {
        return service.listAssignees("vawg", role, ALL).items();
    }

    @Test
    @DisplayName("facilitators: eligible FACILITATION/TRAINING providers, then active professionals; staff detail is the title or CREAW staff")
    void facilitators() {
        List<AssigneeResponseDto> people = list(AssigneeRole.FACILITATOR);

        assertThat(people).extracting(AssigneeResponseDto::name)
                .containsExactly("Mercy Chebet", "Paul Kip", "Brian Otieno", "Faith Otieno", "James Otieno", "Joseph Otieno", "Judy Otieno");
        assertThat(people.get(0).detail()).isEqualTo("Psychosocial counsellor");
        assertThat(people.get(1).detail()).isEqualTo("CREAW staff");
        assertThat(people.get(1).kind()).isEqualTo(PersonKind.STAFF);
        assertThat(people.get(2).kind()).isEqualTo(PersonKind.PROFESSIONAL);
    }

    @Test
    @DisplayName("counsellors: eligible COUNSELLING staff for the pillar, then COUNSELLOR professionals")
    void counsellors() {
        List<AssigneeResponseDto> people = list(AssigneeRole.COUNSELLOR);

        assertThat(people).extracting(AssigneeResponseDto::id).containsExactly(12, 1);
        assertThat(people.get(1).detail()).isEqualTo("Counsellor · Nairobi Women's Hospital");
    }

    @Test
    @DisplayName("staff eligibility uses TRAINING/LEGAL/MEDIATION; partner profession/service rules stay unchanged")
    void staffAndProfessionalsByRole() {
        when(userDirectoryService.listActiveServiceProviders(List.of(StaffServiceCode.TRAINING), VAWG, null)).thenReturn(List.of(new StaffMemberDto(20, "Tom Were", null)));
        when(userDirectoryService.listActiveServiceProviders(List.of(StaffServiceCode.LEGAL), VAWG, null)).thenReturn(List.of(new StaffMemberDto(21, "Lilian Akinyi", null)));
        when(userDirectoryService.listActiveServiceProviders(List.of(StaffServiceCode.MEDIATION), VAWG, null)).thenReturn(List.of(new StaffMemberDto(22, "Moses Kiprop", null)));

        assertThat(list(AssigneeRole.TRAINER)).extracting(AssigneeResponseDto::id).containsExactly(20, 3);
        assertThat(list(AssigneeRole.ADVOCATE)).extracting(AssigneeResponseDto::id).containsExactly(21, 5, 2);
        assertThat(list(AssigneeRole.MEDIATOR)).extracting(AssigneeResponseDto::id).containsExactly(22, 4);
    }

    @Test
    @DisplayName("names and details only: no contact detail reaches the list")
    void noContacts() {
        assertThat(list(AssigneeRole.COUNSELLOR).toString()).doesNotContain("0711");
    }

    @Test
    @DisplayName("without pageSize the whole list is one page; with it the list is paged")
    void paging() {
        var whole = service.listAssignees("vawg", AssigneeRole.FACILITATOR, ALL);
        assertThat(whole.items()).hasSize(7);
        assertThat(whole.totalPages()).isEqualTo(1);

        var second = service.listAssignees("1", AssigneeRole.FACILITATOR, new AssigneeFiltersDto(2, 3, null));
        assertThat(second.items()).extracting(AssigneeResponseDto::name).containsExactly("Faith Otieno", "James Otieno", "Joseph Otieno");
        assertThat(second.totalItems()).isEqualTo(7);
        assertThat(second.totalPages()).isEqualTo(3);
    }

    @Test
    @DisplayName("assignee lists are globally gated by HTTP CRUD; an unknown or inactive pillar is 404")
    void access() {
        assertThat(list(AssigneeRole.COUNSELLOR)).hasSize(2);

        when(pillarService.findActivePillarId("nope")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.listAssignees("nope", AssigneeRole.COUNSELLOR, ALL)).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("requireAssignable accepts someone in the role's list and refuses anyone else on the named field")
    void requireAssignable() {
        assertThatCode(() -> service.requireAssignable("counsellor", VAWG, AssigneeRole.COUNSELLOR, PersonKind.PROFESSIONAL, 1)).doesNotThrowAnyException();
        assertThatCode(() -> service.requireAssignable("counsellor", VAWG, AssigneeRole.COUNSELLOR, PersonKind.STAFF, 12)).doesNotThrowAnyException();
        assertThatThrownBy(() -> service.requireAssignable("counsellor", VAWG, AssigneeRole.COUNSELLOR, PersonKind.PROFESSIONAL, 3))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("counsellor"));
        assertThatThrownBy(() -> service.requireAssignable("counsellor", VAWG, AssigneeRole.COUNSELLOR, PersonKind.STAFF, 1))
                .isInstanceOf(ValidationException.class);
    }
}

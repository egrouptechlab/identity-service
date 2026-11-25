package com.egroup.creawmerl.platform.people.service.professional;

import com.egroup.creawmerl.platform.people.dto.CreatePartnerProfessionalDto;
import com.egroup.creawmerl.platform.people.dto.PartnerProfessionalResponseDto;
import com.egroup.creawmerl.platform.people.dto.PartnerProfessionalFiltersDto;
import com.egroup.creawmerl.platform.people.dto.UpdatePartnerProfessionalDto;
import com.egroup.creawmerl.platform.people.mapper.PartnerProfessionalMapper;
import com.egroup.creawmerl.platform.people.model.PartnerProfessional;
import com.egroup.creawmerl.platform.people.model.PartnerProfessionService;
import com.egroup.creawmerl.platform.people.model.ProfessionType;
import com.egroup.creawmerl.platform.people.repository.PartnerProfessionalRepository;
import com.egroup.creawmerl.platform.people.repository.PartnerInstitutionRepository;
import com.egroup.creawmerl.platform.people.repository.PartnerProfessionServiceRepository;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.RecordStatus;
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
import org.springframework.data.domain.PageImpl;

import java.util.List;
import java.util.Optional;

import static com.egroup.creawmerl.support.LookupRows.institution;
import static com.egroup.creawmerl.support.LookupRows.retired;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Partner professional services: /admin/professionals")
class PartnerProfessionalServicesTest {

    @Mock
    private PartnerProfessionalRepository professionalRepository;
    @Mock
    private PartnerProfessionServiceRepository serviceRepository;
    @Mock
    private PartnerInstitutionRepository institutionRepository;
    @Spy
    private PartnerProfessionalMapper professionalMapper;
    @InjectMocks
    private PartnerProfessionalQueryService queryService;

    private PartnerProfessionalUpdateService updateService;

    static PartnerProfessional professional(final int id, final ProfessionType type, final Integer institutionId) {
        PartnerProfessional professional = new PartnerProfessional();
        professional.setId(id);
        professional.setFirstName("Faith");
        professional.setLastName("Kimani");
        professional.setProfessionType(type);
        professional.setAffiliatedInstitutionId(institutionId);
        professional.setPhoneNumber("0711 900 221");
        return professional;
    }

    private static PartnerProfessionService service(final int professionalId, final String code) {
        PartnerProfessionService service = new PartnerProfessionService();
        service.setProfessionalId(professionalId);
        service.setServiceCode(code);
        return service;
    }

    @BeforeEach
    void wire() {
        updateService = new PartnerProfessionalUpdateService(professionalRepository, institutionRepository, queryService);
        when(institutionRepository.findById(3)).thenReturn(Optional.of(institution(3, 1, "Nairobi Women's Hospital")));
        when(institutionRepository.findById(4)).thenReturn(Optional.of(retired(institution(4, 1, "Closed Clinic"))));
        when(professionalRepository.saveAndFlush(any(PartnerProfessional.class))).thenAnswer(call -> {
            PartnerProfessional saved = call.getArgument(0);
            if (saved.getId() == null) saved.setId(9);
            return saved;
        });
    }

    @Test
    @DisplayName("the list carries each professional's institution name and active service codes, and contacts in full")
    void list() {
        when(professionalRepository.findWithFilters(any(), any())).thenReturn(new PageImpl<>(List.of(professional(1, ProfessionType.COUNSELLOR, 3))));
        when(institutionRepository.findAllById(List.of(3))).thenReturn(List.of(institution(3, 1, "Nairobi Women's Hospital")));
        PartnerProfessionService retiredService = service(1, "LEGAL");
        retiredService.setStatus(RecordStatus.INACTIVE.name());
        when(serviceRepository.findByProfessionalIdInAndDeletedFalse(List.of(1))).thenReturn(List.of(service(1, "PSYCHOSOCIAL"), retiredService));

        PartnerProfessionalResponseDto row = queryService.listProfessionals(new PartnerProfessionalFiltersDto(null, null, null, null, null)).items().getFirst();

        assertThat(row.getAffiliatedInstitutionName()).isEqualTo("Nairobi Women's Hospital");
        assertThat(row.getServiceCodes()).containsExactly("PSYCHOSOCIAL");
        assertThat(row.getPhoneNumber()).isEqualTo("0711 900 221");
    }

    private static CreatePartnerProfessionalDto create(final Integer institutionId) {
        return CreatePartnerProfessionalDto.builder()
                .firstName(" Faith ")
                .middleName("")
                .lastName("Kimani")
                .professionType(ProfessionType.COUNSELLOR)
                .affiliatedInstitutionId(institutionId)
                .phoneNumber("0711 900 221")
                .email("faith.kimani@nwh.example")
                .build();
    }

    @Test
    @DisplayName("create trims names, clears empty optionals, and needs an active institution when one is named")
    void createProfessional() {
        PartnerProfessionalResponseDto created = updateService.createProfessional(create(3));

        assertThat(created.getFirstName()).isEqualTo("Faith");
        assertThat(created.getMiddleName()).isNull();
        assertThat(created.getProfessionType()).isEqualTo(ProfessionType.COUNSELLOR);
        assertThat(created.getAffiliatedInstitutionName()).isEqualTo("Nairobi Women's Hospital");
        assertThat(created.getStatus()).isEqualTo(RecordStatus.ACTIVE.name());
        assertThat(updateService.createProfessional(create(null)).getAffiliatedInstitutionName()).isNull();

        assertThatThrownBy(() -> updateService.createProfessional(create(4)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("affiliated_institution_id"));
    }

    @Test
    @DisplayName("PATCH changes only what is sent: an empty string clears an optional contact, status deactivates")
    void updateProfessional() {
        PartnerProfessional existing = professional(1, ProfessionType.COUNSELLOR, 3);
        existing.setEmail("faith.kimani@nwh.example");
        when(professionalRepository.findById(1)).thenReturn(Optional.of(existing));

        PartnerProfessionalResponseDto updated = updateService.updateProfessional(1,
                UpdatePartnerProfessionalDto.builder()
                        .professionType(ProfessionType.MEDIATOR)
                        .email("")
                        .status(RecordStatus.INACTIVE)
                        .build());

        assertThat(updated.getFirstName()).isEqualTo("Faith");
        assertThat(updated.getProfessionType()).isEqualTo(ProfessionType.MEDIATOR);
        assertThat(updated.getEmail()).isNull();
        assertThat(updated.getPhoneNumber()).isEqualTo("0711 900 221");
        assertThat(updated.getStatus()).isEqualTo(RecordStatus.INACTIVE.name());
    }

    @Test
    @DisplayName("a missing or removed professional → 404")
    void notFound() {
        PartnerProfessional removed = professional(2, ProfessionType.TRAINER, null);
        removed.setDeleted(true);
        when(professionalRepository.findById(2)).thenReturn(Optional.of(removed));

        assertThatThrownBy(() -> queryService.getProfessional(2)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> queryService.getProfessional(99)).isInstanceOf(NotFoundException.class);
    }
}

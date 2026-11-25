package com.egroup.creawmerl.platform.participants.service.organisation;

import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.participants.dto.CreateOrganisationDto;
import com.egroup.creawmerl.platform.participants.dto.OrganisationFiltersDto;
import com.egroup.creawmerl.platform.participants.dto.OrganisationResponseDto;
import com.egroup.creawmerl.platform.participants.dto.UpdateOrganisationDto;
import com.egroup.creawmerl.platform.participants.mapper.OrganisationMapper;
import com.egroup.creawmerl.platform.participants.model.Organisation;
import com.egroup.creawmerl.platform.participants.repository.OrganisationRepository;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Organisation services: the WRO register")
class OrganisationServicesTest {

    private static final int WROS = 5;
    private static final int WARD = 12;

    @Mock
    private OrganisationRepository organisationRepository;
    @Mock
    private LocationService locationService;
    @Mock
    private PillarService pillarService;
    @Mock
    private PermissionEvaluator permissionEvaluator;

    private OrganisationQueryService queryService;
    private OrganisationUpdateService updateService;

    @BeforeEach
    void setUp() {
        OrganisationMapper mapper = new OrganisationMapper();
        queryService = new OrganisationQueryService(organisationRepository, locationService, pillarService, permissionEvaluator, mapper);
        updateService = new OrganisationUpdateService(organisationRepository, queryService, mapper, locationService);
        when(pillarService.findActivePillarId(Organisation.PILLAR_CODE)).thenReturn(Optional.of(WROS));
        when(permissionEvaluator.holds(any(), eq(WROS))).thenReturn(true);
        when(locationService.isWardActive(WARD)).thenReturn(true);
        when(locationService.findWardPlaces(anyCollection())).thenReturn(Map.of());
        when(organisationRepository.saveAndFlush(any(Organisation.class))).thenAnswer(call -> call.getArgument(0));
    }

    private static CreateOrganisationDto newOrganisation(final Integer wardId) {
        return CreateOrganisationDto.builder().name(" Mama Hope Network ").legalForm("NGO").wardId(wardId).hasBankAccount(true).build();
    }

    @Test
    @DisplayName("creating starts due diligence at NOT_STARTED")
    void create() {
        OrganisationResponseDto created = updateService.createOrganisation(newOrganisation(WARD));

        assertThat(created.getName()).isEqualTo("Mama Hope Network");
        assertThat(created.getDueDiligenceStatus()).isEqualTo(Organisation.DUE_DILIGENCE_NOT_STARTED);
    }

    @Test
    @DisplayName("the assessment workflow can update only a supported due-diligence status")
    void assessmentDueDiligenceStatus() {
        Organisation organisation = new Organisation();
        organisation.setId(3);
        when(organisationRepository.findById(3)).thenReturn(Optional.of(organisation));
        when(organisationRepository.saveAndFlush(organisation)).thenReturn(organisation);

        queryService.updateDueDiligenceStatus(3, Organisation.DUE_DILIGENCE_IN_PROGRESS);

        assertThat(organisation.getDueDiligenceStatus()).isEqualTo(Organisation.DUE_DILIGENCE_IN_PROGRESS);
        assertThat(organisation.getDueDiligenceDate()).isNull();
        verify(organisationRepository).saveAndFlush(organisation);
        assertThatThrownBy(() -> queryService.updateDueDiligenceStatus(3, "FAILED"))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("organisations belong to WROs: without the code for WROs, reading, creating and correcting → 403, and nothing is saved")
    void wrosOnly() {
        when(permissionEvaluator.holds(any(), eq(WROS))).thenReturn(false);

        assertThatThrownBy(() -> queryService.getOrganisation(3)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> updateService.createOrganisation(newOrganisation(WARD))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> updateService.updateOrganisation(3, UpdateOrganisationDto.builder().build())).isInstanceOf(ForbiddenException.class);
        verify(organisationRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("an inactive ward is rejected before anything is saved")
    void refused() {
        when(locationService.isWardActive(13)).thenReturn(false);
        assertThatThrownBy(() -> updateService.createOrganisation(newOrganisation(13)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("wardId"));

        verify(organisationRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("an update applies only what is sent; a missing or deleted organisation → 404")
    void update() {
        Organisation existing = new Organisation();
        existing.setId(3);
        existing.setName("Mama Hope Network");
        existing.setLegalForm("NGO");
        when(organisationRepository.findById(3)).thenReturn(Optional.of(existing));

        OrganisationResponseDto updated = updateService.updateOrganisation(3, UpdateOrganisationDto.builder().boardSize(7).build());

        assertThat(updated.getBoardSize()).isEqualTo(7);
        assertThat(updated.getName()).isEqualTo("Mama Hope Network");
        when(organisationRepository.findById(4)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> updateService.updateOrganisation(4, UpdateOrganisationDto.builder().build())).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("the list passes the location filter's wards to the query")
    void list() {
        when(locationService.findWardIdsWithin(1, null, null)).thenReturn(Set.of(WARD));
        when(organisationRepository.findWithFilters(any(), eq(false), eq(Set.of(WARD)), any())).thenReturn(new PageImpl<>(List.of()));
        OrganisationFiltersDto filters = new OrganisationFiltersDto();
        filters.setCountyId(1);

        queryService.listOrganisations(filters);

        verify(organisationRepository).findWithFilters(any(), eq(false), eq(Set.of(WARD)), any());
    }
}

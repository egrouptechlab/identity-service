package com.egroup.creawmerl.platform.people.service;

import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.people.dto.CreatePartnerInstitutionDto;
import com.egroup.creawmerl.platform.people.mapper.PartnerInstitutionMapper;
import com.egroup.creawmerl.platform.people.repository.PartnerInstitutionRepository;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static com.egroup.creawmerl.support.LookupRows.institution;
import static com.egroup.creawmerl.support.LookupRows.retired;
import static org.assertj.core.api.Assertions.tuple;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PartnerInstitutionService: /partner-institutions")
class PartnerInstitutionServiceTest {

    @Mock
    private PartnerInstitutionRepository partnerInstitutionRepository;
    @Mock
    private LocationService locationService;
    @Spy
    private PartnerInstitutionMapper partnerInstitutionMapper;
    @InjectMocks
    private PartnerInstitutionService service;

    @Test
    @DisplayName("the type is stored as sent and the county must be active")
    void createInstitution() {
        when(locationService.isCountyActive(1)).thenReturn(true);
        when(locationService.isCountyActive(2)).thenReturn(false);
        when(locationService.findCountyNames(List.of(1))).thenReturn(Map.of(1, "Nairobi"));

        var created = service.createPartnerInstitution(new CreatePartnerInstitutionDto("Milimani Law Courts", "COURT", 1, null));
        assertThat(created.getInstitutionType()).isEqualTo("COURT");
        assertThat(created.getCountyName()).isEqualTo("Nairobi");

        assertThatThrownBy(() -> service.createPartnerInstitution(new CreatePartnerInstitutionDto("Kisumu Court", "COURT", 2, null)))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("options show the type and the county, never the contact details")
    void options() throws Exception {
        when(partnerInstitutionRepository.findByDeletedFalseOrderByName()).thenReturn(List.of(institution(6, 47, "Milimani Law Courts")));

        var options = service.listOptions();

        assertThat(options.getFirst().getInstitutionType()).isEqualTo("COURT");
        assertThat(options.getFirst().getCountyId()).isEqualTo(47);
        assertThat(new ObjectMapper().writeValueAsString(options)).doesNotContain("0711000000");
    }

    @Test
    @DisplayName("facilities callers can rate are the active institutions whose type isn't excluded, never with contact details")
    void facilities() throws Exception {
        var clinic = institution(6, 47, "Kibera Health Centre");
        clinic.setInstitutionType("HEALTH_FACILITY");
        var court = institution(7, 47, "Milimani Law Courts");
        var closedClinic = retired(institution(8, 47, "Closed Clinic"));
        closedClinic.setInstitutionType("HEALTH_FACILITY");
        when(partnerInstitutionRepository.findByDeletedFalseOrderByName()).thenReturn(List.of(clinic, court, closedClinic));

        var facilities = service.listActiveFacilities(List.of("COURT"));

        assertThat(facilities).extracting("id", "name", "countyId", "type").containsExactly(tuple(6, "Kibera Health Centre", 47, "HEALTH_FACILITY"));
        assertThat(new ObjectMapper().writeValueAsString(facilities)).doesNotContain("0711000000");
    }
}

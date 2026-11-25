package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.platform.feedback.config.FeedbackProperties;
import com.egroup.creawmerl.platform.feedback.dto.ChannelReferenceDataDto;
import com.egroup.creawmerl.platform.feedback.mapper.FeedbackChannelMapper;
import com.egroup.creawmerl.platform.location.dto.CountyNodeResponseDto;
import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.people.dto.FacilityOptionDto;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ChannelReferenceDataService: the menu data every caller shares")
class ChannelReferenceDataServiceTest {

    private static final FacilityOptionDto CLINIC = new FacilityOptionDto(12, "Kibera Health Centre", 4, "HEALTH_FACILITY");

    @Mock
    private LocationService locationService;
    @Mock
    private PartnerInstitutionService partnerInstitutionService;

    private ChannelReferenceDataService service;

    @BeforeEach
    void setUp() {
        FeedbackProperties feedback = new FeedbackProperties(List.of("WAITED_TOO_LONG"), List.of("NEED_HELP"), List.of("MORNING"),
                List.of("en", "sw"), Map.of("USEFUL", List.of("YES", "NO")), Map.of("ussd", 120, "whatsapp", 500));
        service = new ChannelReferenceDataService(locationService, partnerInstitutionService, feedback, ChannelTestData.PROPERTIES,
                new FeedbackChannelMapper());
        when(locationService.listLocationTree()).thenReturn(List.of(
                new CountyNodeResponseDto(4, "Nairobi", true, List.of()), new CountyNodeResponseDto(9, "Retired County", false, List.of())));
        when(partnerInstitutionService.listActiveFacilities(List.of("COURT"))).thenReturn(List.of(CLINIC));
    }

    @Test
    @DisplayName("active counties, rateable facilities (excluded types left out), the answer codes and every label in both languages")
    void contents() {
        ChannelReferenceDataDto data = service.referenceData();

        assertThat(data.counties()).extracting("id", "name").containsExactly(tuple(4, "Nairobi"));
        assertThat(data.facilities()).containsExactly(CLINIC);
        assertThat(data.problemCategories()).containsExactly("WAITED_TOO_LONG");
        assertThat(data.contactReasons()).containsExactly("NEED_HELP");
        assertThat(data.commentMax()).isEqualTo(Map.of("USSD", 120, "WHATSAPP", 500));
        assertThat(data.labels()).isEqualTo(ChannelTestData.LABELS);
    }

    @Test
    @DisplayName("the ETag is the same while nothing changes and different once a facility does, so refreshes are cheap")
    void etag() {
        String first = service.etagOf(service.referenceData());
        assertThat(service.etagOf(service.referenceData())).isEqualTo(first);

        when(partnerInstitutionService.listActiveFacilities(List.of("COURT")))
                .thenReturn(List.of(CLINIC, new FacilityOptionDto(13, "Mathare Clinic", 4, "HEALTH_FACILITY")));
        assertThat(service.etagOf(service.referenceData())).isNotEqualTo(first);
    }
}

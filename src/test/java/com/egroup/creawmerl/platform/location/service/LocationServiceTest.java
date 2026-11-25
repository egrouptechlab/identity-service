package com.egroup.creawmerl.platform.location.service;

import com.egroup.creawmerl.platform.location.mapper.CountyMapper;
import com.egroup.creawmerl.platform.location.mapper.SubCountyMapper;
import com.egroup.creawmerl.platform.location.mapper.WardMapper;
import com.egroup.creawmerl.platform.location.repository.CountyRepository;
import com.egroup.creawmerl.platform.location.repository.SubCountyRepository;
import com.egroup.creawmerl.platform.location.repository.WardRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static com.egroup.creawmerl.support.LookupRows.county;
import static com.egroup.creawmerl.support.LookupRows.retired;
import static com.egroup.creawmerl.support.LookupRows.subCounty;
import static com.egroup.creawmerl.support.LookupRows.ward;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("LocationService: locations for other modules")
class LocationServiceTest {

    @Mock
    private CountyRepository countyRepository;
    @Mock
    private SubCountyRepository subCountyRepository;
    @Mock
    private WardRepository wardRepository;
    @Spy
    private CountyMapper countyMapper;
    @Spy
    private SubCountyMapper subCountyMapper;
    @Spy
    private WardMapper wardMapper;
    @InjectMocks
    private LocationService service;

    @Test
    @DisplayName("the tree is county → sub-county → ward; children of a deleted parent are left out")
    void tree() {
        when(countyRepository.findByDeletedFalseOrderByName()).thenReturn(List.of(county(47, "Nairobi")));
        // Sub-county 291 belongs to a deleted county, so it has no place in the tree.
        when(subCountyRepository.findByDeletedFalseOrderByName()).thenReturn(List.of(subCounty(290, 47, "Westlands"), subCounty(291, 99, "Orphan")));
        when(wardRepository.findByDeletedFalseOrderByName()).thenReturn(List.of(ward(311, 290, "Parklands")));

        var tree = service.listLocationTree();

        assertThat(tree).hasSize(1);
        assertThat(tree.getFirst().subCounties()).hasSize(1);
        assertThat(tree.getFirst().subCounties().getFirst().wards().getFirst().name()).isEqualTo("Parklands");
    }

    @Test
    @DisplayName("a county is active only when it exists and isn't retired")
    void countyActive() {
        when(countyRepository.findById(1)).thenReturn(Optional.of(county(1, "Nairobi")));
        when(countyRepository.findById(2)).thenReturn(Optional.of(retired(county(2, "Kisumu"))));

        assertThat(service.isCountyActive(1)).isTrue();
        assertThat(service.isCountyActive(2)).isFalse();
        assertThat(service.isCountyActive(3)).isFalse();
        assertThat(service.isCountyActive(null)).isFalse();
    }
}

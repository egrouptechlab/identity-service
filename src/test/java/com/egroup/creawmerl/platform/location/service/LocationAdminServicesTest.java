package com.egroup.creawmerl.platform.location.service;

import com.egroup.creawmerl.platform.location.dto.CreateCountyDto;
import com.egroup.creawmerl.platform.location.dto.CreateSubCountyDto;
import com.egroup.creawmerl.platform.location.dto.CreateWardDto;
import com.egroup.creawmerl.platform.location.dto.UpdateCountyDto;
import com.egroup.creawmerl.platform.location.dto.UpdateSubCountyDto;
import com.egroup.creawmerl.platform.location.dto.UpdateWardDto;
import com.egroup.creawmerl.platform.location.dto.WardResponseDto;
import com.egroup.creawmerl.platform.location.mapper.CountyMapper;
import com.egroup.creawmerl.platform.location.mapper.SubCountyMapper;
import com.egroup.creawmerl.platform.location.mapper.WardMapper;
import com.egroup.creawmerl.platform.location.model.County;
import com.egroup.creawmerl.platform.location.model.SubCounty;
import com.egroup.creawmerl.platform.location.model.Ward;
import com.egroup.creawmerl.platform.location.repository.CountyRepository;
import com.egroup.creawmerl.platform.location.repository.SubCountyRepository;
import com.egroup.creawmerl.platform.location.repository.WardRepository;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import com.egroup.creawmerl.shared.exception.ApiException;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.lookup.LookupRules;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.support.LookupRows;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;

import java.util.List;
import java.util.Optional;

import static com.egroup.creawmerl.support.LookupRows.county;
import static com.egroup.creawmerl.support.LookupRows.retired;
import static com.egroup.creawmerl.support.LookupRows.subCounty;
import static com.egroup.creawmerl.support.LookupRows.ward;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Location admin services: /counties, /sub-counties and /wards")
class LocationAdminServicesTest {

    @Mock
    private CountyRepository countyRepository;
    @Mock
    private SubCountyRepository subCountyRepository;
    @Mock
    private WardRepository wardRepository;
    @Mock
    private PermissionEvaluator permissionEvaluator;
    @Spy
    private CountyMapper countyMapper;
    @Spy
    private SubCountyMapper subCountyMapper;
    @Spy
    private WardMapper wardMapper;
    @InjectMocks
    private CountyAdminService countyService;
    @InjectMocks
    private SubCountyAdminService subCountyService;
    @InjectMocks
    private WardAdminService wardService;

    @Test
    @DisplayName("a county name used by any other row, retired or not, ignoring case → 422 DUPLICATE")
    void duplicateName() {
        when(countyRepository.findByNameIgnoreCase("NAIROBI")).thenReturn(Optional.of(retired(county(1, "Nairobi"))));

        assertThatThrownBy(() -> countyService.createCounty(new CreateCountyDto(" NAIROBI ")))
                .isInstanceOfSatisfying(ValidationException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE);
                    assertThat(e.getMessage()).isEqualTo(LookupRules.NAME_TAKEN);
                });
    }

    @Test
    @DisplayName("renaming a row to its own name in another case is fine")
    void renameToItself() {
        County nairobi = county(1, "Nairobi");
        when(countyRepository.findById(1)).thenReturn(Optional.of(nairobi));
        when(countyRepository.findByNameIgnoreCase("NAIROBI")).thenReturn(Optional.of(nairobi));

        assertThat(countyService.updateCounty(1, new UpdateCountyDto("NAIROBI", null, null)).getName()).isEqualTo("NAIROBI");
    }

    @Test
    @DisplayName("an unknown id → 404")
    void notFound() {
        when(countyRepository.findById(9)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> countyService.updateCounty(9, new UpdateCountyDto("x", null, null))).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("a county can't be deactivated or deleted while it has an active sub-county")
    void countyWithActiveChildren() {
        when(countyRepository.findById(1)).thenAnswer(call -> Optional.of(county(1, "Nairobi")));
        when(subCountyRepository.existsByCountyIdAndStatusAndDeletedFalse(1, RecordStatus.ACTIVE.name())).thenReturn(true);

        assertThatThrownBy(() -> countyService.updateCounty(1, new UpdateCountyDto(null, RecordStatus.INACTIVE, null)))
                .isInstanceOf(ValidationException.class).hasMessageContaining("sub-counties first");
        assertThatThrownBy(() -> countyService.deleteCounty(1))
                .isInstanceOf(ValidationException.class);
        verify(countyRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("a county with no active sub-county can be retired")
    void countyWithoutActiveChildren() {
        when(countyRepository.findById(1)).thenReturn(Optional.of(county(1, "Nairobi")));

        assertThat(countyService.updateCounty(1, new UpdateCountyDto(null, RecordStatus.INACTIVE, "Merged")).getStatus()).isEqualTo(RecordStatus.INACTIVE.name());
        verify(countyRepository).saveAndFlush(any(County.class));
    }

    @Test
    @DisplayName("a sub-county is created only under an active county, and names are unique within it")
    void createSubCounty() {
        when(countyRepository.findById(1)).thenReturn(Optional.of(retired(county(1, "Nairobi"))));
        assertThatThrownBy(() -> subCountyService.createSubCounty(new CreateSubCountyDto("Westlands", 1)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("county_id"));

        when(countyRepository.findById(2)).thenReturn(Optional.of(county(2, "Kisumu")));
        when(subCountyRepository.findByCountyIdAndNameIgnoreCase(2, "Central")).thenReturn(Optional.of(subCounty(5, 2, "central")));
        assertThatThrownBy(() -> subCountyService.createSubCounty(new CreateSubCountyDto("Central", 2)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE));

        assertThat(subCountyService.createSubCounty(new CreateSubCountyDto("Kisumu East", 2)).getCountyName()).isEqualTo("Kisumu");
    }

    @Test
    @DisplayName("a sub-county's county is fixed: the same id is accepted, a different one is 422")
    void parentFixed() {
        when(subCountyRepository.findById(5)).thenReturn(Optional.of(subCounty(5, 1, "Westlands")));
        when(countyRepository.findById(1)).thenReturn(Optional.of(county(1, "Nairobi")));

        assertThatThrownBy(() -> subCountyService.updateSubCounty(5, new UpdateSubCountyDto(null, 2, null, null)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("county_id"));
        assertThat(subCountyService.updateSubCounty(5, new UpdateSubCountyDto(null, 1, null, null)).getCountyId()).isEqualTo(1);
    }

    @Test
    @DisplayName("a sub-county can't be reactivated under an inactive county, nor retired while it has active wards")
    void subCountyStatusRules() {
        when(subCountyRepository.findById(5)).thenAnswer(call -> Optional.of(retired(subCounty(5, 1, "Westlands"))));
        when(countyRepository.findById(1)).thenReturn(Optional.of(retired(county(1, "Nairobi"))));
        assertThatThrownBy(() -> subCountyService.updateSubCounty(5, new UpdateSubCountyDto(null, null, RecordStatus.ACTIVE, null)))
                .isInstanceOf(ValidationException.class).hasMessageContaining("county is not active");

        when(subCountyRepository.findById(6)).thenReturn(Optional.of(subCounty(6, 1, "Kasarani")));
        when(wardRepository.existsBySubCountyIdAndStatusAndDeletedFalse(6, RecordStatus.ACTIVE.name())).thenReturn(true);
        assertThatThrownBy(() -> subCountyService.updateSubCounty(6, new UpdateSubCountyDto(null, null, RecordStatus.INACTIVE, null)))
                .isInstanceOf(ValidationException.class).hasMessageContaining("wards first");
        verify(subCountyRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("a ward is created only under an active sub-county and returns its sub-county and county names")
    void createWard() {
        when(subCountyRepository.findById(5)).thenReturn(Optional.of(subCounty(5, 1, "Westlands")));
        when(countyRepository.findById(1)).thenReturn(Optional.of(county(1, "Nairobi")));

        WardResponseDto ward = wardService.createWard(new CreateWardDto("Parklands", 5));

        assertThat(ward.getSubCountyName()).isEqualTo("Westlands");
        assertThat(ward.getCountyId()).isEqualTo(1);
        assertThat(ward.getCountyName()).isEqualTo("Nairobi");
        verify(wardRepository).saveAndFlush(any(Ward.class));
    }

    @Test
    @DisplayName("a ward can't move, nor be reactivated under an inactive sub-county")
    void wardRules() {
        when(wardRepository.findById(7)).thenAnswer(call -> Optional.of(retired(ward(7, 5, "Parklands"))));
        when(subCountyRepository.findById(5)).thenReturn(Optional.of(retired(subCounty(5, 1, "Westlands"))));

        assertThatThrownBy(() -> wardService.updateWard(7, new UpdateWardDto(null, 6, null, null))).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> wardService.updateWard(7, new UpdateWardDto(null, null, RecordStatus.ACTIVE, null)))
                .isInstanceOf(ApiException.class).hasMessageContaining("sub-county is not active");
        verify(wardRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("a deleted ward can be restored under an active sub-county")
    void restoreWard() {
        Ward deleted = ward(7, 5, "Parklands");
        deleted.setDeleted(true);
        when(wardRepository.findById(7)).thenReturn(Optional.of(deleted));
        when(subCountyRepository.findById(5)).thenReturn(Optional.of(subCounty(5, 1, "Westlands")));

        assertThat(wardService.restoreWard(7).isDeleted()).isFalse();
    }

    @Test
    @DisplayName("a sub-county's derived county name resolves for a retired county")
    void retiredParentName() {
        SubCounty westlands = subCounty(5, 1, "Westlands");
        when(subCountyRepository.findById(5)).thenReturn(Optional.of(westlands));
        when(countyRepository.findById(1)).thenReturn(Optional.of(retired(county(1, "Nairobi"))));

        assertThat(subCountyService.updateSubCounty(5, new UpdateSubCountyDto("West", null, null, null)).getCountyName()).isEqualTo("Nairobi");
    }

    @Test
    @DisplayName("wards carry their sub-county name and their county's id and name, retired or not")
    void wardNames() {
        when(wardRepository.findWithFilters(any(), any())).thenReturn(new PageImpl<>(List.of(ward(7, 5, "Parklands"))));
        when(subCountyRepository.findAllById(List.of(5))).thenReturn(List.of(subCounty(5, 1, "Westlands")));
        when(countyRepository.findAllById(List.of(1))).thenReturn(List.of(retired(county(1, "Nairobi"))));

        WardResponseDto row = wardService.listWards(LookupRows.filters()).items().getFirst();

        assertThat(row.getSubCountyName()).isEqualTo("Westlands");
        assertThat(row.getCountyId()).isEqualTo(1);
        assertThat(row.getCountyName()).isEqualTo("Nairobi");
    }

    @Test
    @DisplayName("filters are passed to the query with id-ordered paging")
    void paging() {
        LookupFiltersDto filters = new LookupFiltersDto(2, 10, "nai", null, null, null, null, null, null);
        when(countyRepository.findWithFilters(filters, filters.toPageable())).thenReturn(new PageImpl<>(List.of(), filters.toPageable(), 11));

        var page = countyService.listCounties(filters);

        assertThat(page.page()).isEqualTo(2);
        assertThat(page.totalItems()).isEqualTo(11);
        assertThat(filters.toPageable().getSort().getOrderFor("id")).isNotNull();
    }
}

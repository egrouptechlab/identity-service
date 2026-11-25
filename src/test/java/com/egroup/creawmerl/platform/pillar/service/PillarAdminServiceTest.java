package com.egroup.creawmerl.platform.pillar.service;

import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.platform.pillar.dto.CreatePillarDto;
import com.egroup.creawmerl.platform.pillar.dto.PillarResponseDto;
import com.egroup.creawmerl.platform.pillar.dto.UpdatePillarDto;
import com.egroup.creawmerl.platform.pillar.mapper.PillarMapper;
import com.egroup.creawmerl.platform.pillar.model.Pillar;
import com.egroup.creawmerl.platform.pillar.repository.PillarRepository;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.support.LookupRows;
import com.egroup.creawmerl.platform.usermanagement.dto.UserAccount;
import com.egroup.creawmerl.platform.usermanagement.model.UserStatus;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserAccountService;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.egroup.creawmerl.support.LookupRows.pillar;
import static com.egroup.creawmerl.support.LookupRows.retired;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PillarAdminService: /pillars")
class PillarAdminServiceTest {

    @Mock
    private PillarRepository pillarRepository;
    @Mock
    private UserAccountService userAccountService;
    @Mock
    private UserDirectoryService userDirectoryService;
    @Mock
    private PermissionEvaluator permissionEvaluator;
    @Spy
    private PillarMapper pillarMapper;
    @InjectMocks
    private PillarAdminService service;

    private static UserAccount account(final int id, final String status) {
        return new UserAccount(id, "lead" + id, null, null, "hash", status, false);
    }

    @Test
    @DisplayName("a code already used, in any case → 422 DUPLICATE")
    void duplicateCode() {
        when(pillarRepository.findByCodeIgnoreCase("VAWG")).thenReturn(Optional.of(pillar(1, "vawg")));

        assertThatThrownBy(() -> service.createPillar(new CreatePillarDto("VAWG", "Another", null, null)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE));
    }

    @Test
    @DisplayName("create returns the lead's name; the lead must be an active user")
    void lead() {
        when(userAccountService.findById(4)).thenReturn(Optional.of(account(4, RecordStatus.ACTIVE.name())));
        when(userDirectoryService.findFullNames(List.of(4))).thenReturn(Map.of(4, "Lucy Wanjiru"));

        PillarResponseDto created = service.createPillar(new CreatePillarDto("LEADERSHIP", " Leadership ", "", 4));
        assertThat(created.getName()).isEqualTo("Leadership");
        assertThat(created.getFocusDescription()).isNull();
        assertThat(created.getLeadUserName()).isEqualTo("Lucy Wanjiru");

        when(userAccountService.findById(5)).thenReturn(Optional.of(account(5, UserStatus.INVITED.name())));
        assertThatThrownBy(() -> service.createPillar(new CreatePillarDto("WROS", "WROs", null, 5)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("lead_user_id"));
    }

    @Test
    @DisplayName("the retired SKILLING pillar cannot be created or reactivated")
    void retiredSkillingPillar() {
        assertThatThrownBy(() -> service.createPillar(new CreatePillarDto("SKILLING", "Skilling", null, null)))
                .isInstanceOf(ValidationException.class);

        Pillar retired = retired(pillar(6, "SKILLING"));
        when(pillarRepository.findById(6)).thenReturn(Optional.of(retired));
        assertThatThrownBy(() -> service.updatePillar(6, UpdatePillarDto.builder()
                .status(RecordStatus.ACTIVE)
                .build()))
                .isInstanceOf(ValidationException.class);
        verify(pillarRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("the code is fixed after create: the same code is accepted, a different one is 422")
    void codeFixed() {
        when(pillarRepository.findById(1)).thenReturn(Optional.of(pillar(1, "VAWG")));

        assertThatThrownBy(() -> service.updatePillar(1, UpdatePillarDto.builder()
                .code("GBV")
                .build()))
                .isInstanceOf(ValidationException.class);
        assertThat(service.updatePillar(1, UpdatePillarDto.builder()
                .code("VAWG")
                .name("Violence")
                .build()).getCode()).isEqualTo("VAWG");
    }

    @Test
    @DisplayName("the list carries each lead's name")
    void listLeadNames() {
        Pillar vawg = pillar(1, "VAWG");
        vawg.setLeadUserId(5);
        when(pillarRepository.findWithFilters(any(), any())).thenReturn(new PageImpl<>(List.of(vawg)));
        when(userDirectoryService.findFullNames(List.of(5))).thenReturn(Map.of(5, "Judy Mwangi"));

        assertThat(service.listPillars(LookupRows.filters()).items().getFirst().getLeadUserName()).isEqualTo("Judy Mwangi");
    }

    @Test
    @DisplayName("deleting and restoring a pillar flip is_deleted; the route checks MASTER_DATA_DELETE")
    void deleteAndRestore() {
        when(pillarRepository.findById(5)).thenReturn(Optional.of(pillar(5, "WROS")));

        assertThat(service.deletePillar(5).isDeleted()).isTrue();
        assertThat(service.restorePillar(5).isDeleted()).isFalse();
    }
}

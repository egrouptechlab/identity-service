package com.egroup.creawmerl.platform.usermanagement.service.user;

import com.egroup.creawmerl.platform.usermanagement.dto.CreateUserServiceAssignmentDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UpdateStatusDto;
import com.egroup.creawmerl.platform.usermanagement.mapper.UserServiceAssignmentMapper;
import com.egroup.creawmerl.platform.usermanagement.model.StaffServiceCode;
import com.egroup.creawmerl.platform.usermanagement.model.UserServiceAssignment;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.UserServiceAssignmentRepository;
import com.egroup.creawmerl.platform.usermanagement.service.access.AccessAdministrationService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarDirectory;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import static com.egroup.creawmerl.platform.usermanagement.AccessRows.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceAssignmentServiceTest {

    @Mock private UserServiceAssignmentRepository assignmentRepository;
    @Mock private UserRepository userRepository;
    @Mock private PillarDirectory pillarDirectory;
    @Mock private AccessAdministrationService accessAdministrationService;
    @Spy private UserServiceAssignmentMapper mapper;
    @InjectMocks private UserServiceAssignmentService service;

    private static final CreateUserServiceAssignmentDto CREATE = new CreateUserServiceAssignmentDto(2, 1, StaffServiceCode.LEGAL);

    @BeforeEach
    void references() {
        lenient().when(userRepository.findById(2)).thenReturn(Optional.of(user(2, "officer")));
        lenient().when(pillarDirectory.isActive(1)).thenReturn(true);
        lenient().when(pillarDirectory.findNamesById()).thenReturn(Map.of(1, "VAWG"));
    }

    private UserServiceAssignment existing() {
        var row = new UserServiceAssignment();
        row.setId(5);
        row.setUserId(2);
        row.setPillarId(1);
        row.setServiceCode(StaffServiceCode.LEGAL);
        when(assignmentRepository.findById(5)).thenReturn(Optional.of(row));
        return row;
    }

    @Test
    void createsExplicitEligibilityWithoutAnyRoleOrPermissionWrite() {
        var result = service.createAssignment(CREATE);
        assertThat(result.getServiceCode()).isEqualTo(StaffServiceCode.LEGAL);
        assertThat(result.getPillarName()).isEqualTo("VAWG");
        assertThat(result.toString()).doesNotContain("@", "password");
        verify(accessAdministrationService).requireManagedTarget(2);
        verify(assignmentRepository).saveAndFlush(any(UserServiceAssignment.class));
    }

    @Test
    void duplicateIncludingRetiredAssignmentIsRejected() {
        when(assignmentRepository.findByUserIdAndPillarIdAndServiceCode(2, 1, StaffServiceCode.LEGAL))
                .thenReturn(Optional.of(new UserServiceAssignment()));
        assertThatThrownBy(() -> service.createAssignment(CREATE)).isInstanceOf(ValidationException.class);
        verify(assignmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void inactiveReferencesAreRejected() {
        when(pillarDirectory.isActive(1)).thenReturn(false);
        assertThatThrownBy(() -> service.createAssignment(CREATE)).isInstanceOf(ValidationException.class);
        when(userRepository.findById(2)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.createAssignment(CREATE)).isInstanceOf(ValidationException.class);
    }

    @Test
    void statusChangesPreserveIdentityAndValidateReactivation() {
        var row = existing();
        assertThat(service.updateAssignment(5, new UpdateStatusDto(RecordStatus.INACTIVE)).getStatus()).isEqualTo("INACTIVE");
        when(pillarDirectory.isActive(1)).thenReturn(false);
        assertThatThrownBy(() -> service.updateAssignment(5, new UpdateStatusDto(RecordStatus.ACTIVE))).isInstanceOf(ValidationException.class);
        assertThat(row.getServiceCode()).isEqualTo(StaffServiceCode.LEGAL);
        when(pillarDirectory.isActive(1)).thenReturn(true);
        assertThat(service.updateAssignment(5, new UpdateStatusDto(RecordStatus.ACTIVE)).getStatus()).isEqualTo("ACTIVE");
    }

    @Test
    void missingRowsAndProtectedTargetsAreExplicitFailures() {
        assertThatThrownBy(() -> service.updateAssignment(99, new UpdateStatusDto(RecordStatus.ACTIVE))).isInstanceOf(NotFoundException.class);
        existing();
        doThrow(new ForbiddenException("Protected target.")).when(accessAdministrationService).requireManagedTarget(2);
        assertThatThrownBy(() -> service.updateAssignment(5, new UpdateStatusDto(RecordStatus.INACTIVE))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.createAssignment(CREATE)).isInstanceOf(ForbiddenException.class);
        verify(assignmentRepository, never()).saveAndFlush(any());
    }
}

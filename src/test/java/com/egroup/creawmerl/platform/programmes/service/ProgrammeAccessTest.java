package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.programmes.model.*;
import com.egroup.creawmerl.platform.programmes.repository.*;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.shared.exception.*;
import com.egroup.creawmerl.shared.security.PermissionCode;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProgrammeAccessTest {
    private final PillarService pillars = mock(PillarService.class);
    private final PermissionEvaluator permissions = mock(PermissionEvaluator.class);
    private final ProgrammeGroupRepository groups = mock(ProgrammeGroupRepository.class);
    private final ProgrammeAccess access = new ProgrammeAccess(pillars, permissions, groups);

    @Test
    void unwritableNewPillarIsForbidden() {
        when(pillars.findActivePillarId("srhr")).thenReturn(Optional.of(3));
        assertThatThrownBy(() -> access.requireNew("srhr", PermissionCode.PARTICIPANT_WRITE)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void storedPillarDecidesAccessAndMismatchedPathIsNotFound() {
        var group = new ProgrammeGroup();
        group.setPillarId(2);
        when(groups.findById(4)).thenReturn(Optional.of(group));
        when(pillars.findActivePillarId("srhr")).thenReturn(Optional.of(3));
        assertThatThrownBy(() -> access.group("srhr", 4, PermissionCode.PARTICIPANT_READ, false)).isInstanceOf(NotFoundException.class);
        verify(permissions).require(PermissionCode.PARTICIPANT_READ, 2);
    }

    @Test
    void portalWritersLockGroupBeforeSession() {
        var sessions = mock(ActivitySessionRepository.class);
        var programmeAccess = mock(ProgrammeAccess.class);
        var session = new ActivitySession();
        session.setPillarId(2);
        session.setGroupId(4);
        when(sessions.findById(8)).thenReturn(Optional.of(session));
        when(sessions.findLockedById(8)).thenReturn(Optional.of(session));
        var group = new ProgrammeGroup();
        group.setApprovalStatus(GroupApprovalStatus.APPROVED);
        when(programmeAccess.group(4, PermissionCode.RECORD_WRITE, true)).thenReturn(group);
        new ActivitySessionAccess(sessions, programmeAccess, new GroupActivityRules(programmeAccess)).load(8, PermissionCode.RECORD_WRITE, true);
        var order = inOrder(programmeAccess, sessions);
        order.verify(programmeAccess).group(4, PermissionCode.RECORD_WRITE, true);
        order.verify(sessions).findLockedById(8);
    }

    @Test
    void portalCannotBypassGroupApprovalForNewAttendance() {
        var sessions = mock(ActivitySessionRepository.class);
        var programmeAccess = mock(ProgrammeAccess.class);
        var session = new ActivitySession();
        session.setPillarId(2);
        session.setGroupId(4);
        when(sessions.findById(8)).thenReturn(Optional.of(session));
        when(programmeAccess.group(4, PermissionCode.RECORD_WRITE, true)).thenReturn(new ProgrammeGroup());
        var sessionAccess = new ActivitySessionAccess(sessions, programmeAccess, new GroupActivityRules(programmeAccess));
        assertThatThrownBy(() -> sessionAccess.load(8, PermissionCode.RECORD_WRITE, true))
                .isInstanceOfSatisfying(ValidationException.class, error ->
                        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.GROUP_NOT_APPROVED));
    }
}

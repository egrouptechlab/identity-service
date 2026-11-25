package com.egroup.creawmerl.reporting.service.access;

import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Who may see or change projects and their reports: each belongs to its project's pillar
 * ({@code project.pillar_id}), and the caller needs the {@code REPORT_*} code for that pillar.
 * Another pillar's project or report is a 404; a new one in a pillar the caller can't write is a 403.
 */
@Component
@RequiredArgsConstructor
public class ReportAccess {

    private final PermissionEvaluator permissionEvaluator;

    /** The pillars the caller may read projects and reports in. */
    public PillarScope findReadScope() {
        return permissionEvaluator.findPillarsWith(PermissionCode.REPORT_READ);
    }

    /** {@code code} for an existing project's or report's pillar: 403 when held nowhere, 404 when only for other pillars. */
    public void require(final PermissionCode code, final int pillarId) {
        permissionEvaluator.require(code, pillarId);
    }

    /** 403 unless the caller holds {@code code} for the pillar a request body names. */
    public void requireForNew(final PermissionCode code, final int pillarId) {
        if (!permissionEvaluator.holds(code, pillarId)) {
            throw new ForbiddenException(UserMessages.NO_PERMISSION);
        }
    }
}

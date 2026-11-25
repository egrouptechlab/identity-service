package com.egroup.creawmerl.platform.usermanagement.service.access;

import com.egroup.creawmerl.platform.usermanagement.dto.PillarOptionResponseDto;

import java.util.List;
import java.util.Map;

/**
 * What usermanagement needs to know about pillars, implemented by the pillar module's
 * {@code PillarService}. Declared here so usermanagement doesn't depend on pillar, which itself
 * needs {@link PermissionEvaluator}: the two modules would otherwise depend on each other.
 */
public interface PillarDirectory {

    /** Whether {@code pillarId} names an active pillar. */
    boolean isActive(Integer pillarId);

    /** Every pillar's name by id, retired ones included, so old rows still show a label. */
    Map<Integer, String> findNamesById();

    /** Active pillars as workflow/filter choices, in id order. */
    List<PillarOptionResponseDto> listActivePillarOptions();
}

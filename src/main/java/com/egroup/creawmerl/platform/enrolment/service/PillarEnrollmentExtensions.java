package com.egroup.creawmerl.platform.enrolment.service;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The pillar modules' {@link PillarEnrollmentExtension}s, found by pillar id. A pillar without one gets the
 * interface's defaults: no service paths, graduation or progress.
 */
@Component
class PillarEnrollmentExtensions {

    /** Stands in for the pillars no module extends. */
    private static final PillarEnrollmentExtension NONE = () -> "";

    private final Map<String, PillarEnrollmentExtension> byPillarCode;
    private final PillarService pillarService;

    PillarEnrollmentExtensions(final ObjectProvider<PillarEnrollmentExtension> extensions, final PillarService pillarService) {
        this.byPillarCode = extensions.orderedStream().collect(Collectors.toMap(PillarEnrollmentExtension::pillarCode, Function.identity()));
        this.pillarService = pillarService;
    }

    /** The extension of the pillar with {@code pillarId}, or the defaults. */
    PillarEnrollmentExtension forPillar(final int pillarId) {
        return byPillarCode.getOrDefault(pillarService.findCodesById().get(pillarId), NONE);
    }
}

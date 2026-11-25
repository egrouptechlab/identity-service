package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.GraduationRejectionDto;
import com.egroup.creawmerl.pillars.wee.dto.GraduationResponseDto;
import com.egroup.creawmerl.pillars.wee.model.GraduationStatus;
import com.egroup.creawmerl.pillars.wee.model.WeeGraduation;
import com.egroup.creawmerl.pillars.wee.repository.WeeGraduationRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Objects;

/**
 * The pillar lead's decision on a recommended graduation (the route needs {@code GRADUATION_APPROVE}
 * for WEE). Only a {@code RECOMMENDED} graduation is decided, and never by whoever recommended it.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GraduationApprovalService {

    private final WeeGraduationRepository graduationRepository;
    private final GraduationQueryService queryService;
    private final Clock clock;

    /** {@code RECOMMENDED} → {@code APPROVED}, which unlocks the app's graduation form. */
    @Auditable(payloadIndex = -1)
    @Transactional
    public GraduationResponseDto approve(final int graduationId) {
        WeeGraduation graduation = findRecommended(graduationId);
        graduation.setGraduationStatus(GraduationStatus.APPROVED);
        graduation.setApprovedBy(CurrentUser.requireId());
        graduation.setApprovedAt(clock.instant());
        graduationRepository.saveAndFlush(graduation);
        log.info("[WEE][Graduation] graduation approved: graduationId={}, enrollmentId={}", graduationId, graduation.getEnrollmentId());
        return queryService.toDto(graduation);
    }

    /** {@code RECOMMENDED} → {@code REJECTED} with the reason; a later visit may recommend it again. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public GraduationResponseDto reject(final int graduationId, final GraduationRejectionDto dto) {
        WeeGraduation graduation = findRecommended(graduationId);
        graduation.setGraduationStatus(GraduationStatus.REJECTED);
        graduation.setRejectionReason(dto.reason().trim());
        graduationRepository.saveAndFlush(graduation);
        log.info("[WEE][Graduation] graduation rejected: graduationId={}, enrollmentId={}", graduationId, graduation.getEnrollmentId());
        return queryService.toDto(graduation);
    }

    private WeeGraduation findRecommended(final int graduationId) {
        WeeGraduation graduation = queryService.findGraduation(graduationId);
        if (graduation.getGraduationStatus() != GraduationStatus.RECOMMENDED) {
            throw ValidationException.field("graduationStatus", "Only a recommended graduation can be approved or rejected.");
        }
        if (Objects.equals(graduation.getRecommendedBy(), CurrentUser.requireId())) {
            throw new ForbiddenException("You recommended this graduation, so someone else decides it.");
        }
        return graduation;
    }
}

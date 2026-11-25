package com.egroup.creawmerl.platform.enrolment.service;

import com.egroup.creawmerl.platform.enrolment.dto.PillarEnrollmentResponseDto;
import com.egroup.creawmerl.platform.enrolment.dto.UpdatePillarEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.model.Enrollment;
import com.egroup.creawmerl.platform.enrolment.repository.EnrollmentRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Corrects an enrolment from the pillar's register on the portal: only its entry category, under global {@code UPDATE}. */
@Slf4j
@Service
@RequiredArgsConstructor
public class PillarEnrollmentUpdateService {

    private final EnrollmentRepository enrollmentRepository;
    private final EnrollmentAccess access;
    private final PillarEnrollmentQueryService queryService;

    /** Sets the entry category when sent; 404 for another pillar's enrolment. */
    @Auditable(payloadIndex = 2)
    @Transactional
    public PillarEnrollmentResponseDto updateEnrollment(final String pillar, final int enrollmentId, final UpdatePillarEnrollmentDto dto) {
        int pillarId = access.requirePillar(pillar);
        Enrollment enrollment = queryService.findInPillar(enrollmentId, pillarId);
        if (dto.entryCategory() != null) {
            enrollment.setEntryCategory(dto.entryCategory().trim());
        }
        enrollmentRepository.saveAndFlush(enrollment);
        log.info("[ENROLMENT][Update] enrolment updated: enrollmentId={}, pillarId={}", enrollmentId, pillarId);
        return queryService.toPillarResponseDto(enrollment);
    }
}

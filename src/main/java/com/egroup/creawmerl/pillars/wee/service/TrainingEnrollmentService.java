package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.service.WeeEnrollmentAccess;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.people.model.AssigneeRole;
import com.egroup.creawmerl.platform.people.model.PersonKind;
import com.egroup.creawmerl.platform.people.service.assignee.AssigneeService;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import com.egroup.creawmerl.pillars.wee.dto.CreateTrainingEnrollmentDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingEnrollmentResponseDto;
import com.egroup.creawmerl.pillars.wee.dto.UpdateTrainingEnrollmentDto;
import com.egroup.creawmerl.pillars.wee.mapper.TrainingEnrollmentMapper;
import com.egroup.creawmerl.pillars.wee.model.TrainingEnrollment;
import com.egroup.creawmerl.pillars.wee.repository.TrainingEnrollmentRepository;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/** Creates and corrects WEE skills-training placements. */
@Slf4j
@Service
@RequiredArgsConstructor
public class TrainingEnrollmentService {

    private final TrainingEnrollmentRepository enrollmentRepository;
    private final WeeEnrollmentAccess access;
    private final PartnerInstitutionService institutionService;
    private final AssigneeService assigneeService;
    private final TrainingEnrollmentMapper enrollmentMapper;

    @Auditable
    @Transactional
    public TrainingEnrollmentResponseDto createPlacement(final CreateTrainingEnrollmentDto dto) {
        access.requireLiveEnrollment(dto.getEnrollmentId());
        if (enrollmentRepository.existsByEnrollmentIdAndDeletedFalseAndStatus(dto.getEnrollmentId(), "ACTIVE")) {
            throw ValidationException.duplicate("enrollmentId", "This WEE enrolment already has a live training placement.");
        }
        requireActiveInstitution(dto.getPartnerInstitutionId());
        requireAssignableTrainer(dto.getTrainerProfessionalId());

        TrainingEnrollment placement = enrollmentMapper.toNewPlacement(dto, dto.getEnrollmentId());
        placement.setCurrentWorkStatus(TrainingRules.normalizeWorkStatus(placement.getCurrentWorkStatus()));
        TrainingRules.validateLifecycle(placement);
        enrollmentRepository.saveAndFlush(placement);
        log.info("[WEE][Training] placement created from the portal: placementId={}, enrollmentId={}, partnerInstitutionId={}", placement.getId(), placement.getEnrollmentId(), placement.getPartnerInstitutionId());
        return response(placement);
    }

    @Auditable(payloadIndex = 1)
    @Transactional
    public TrainingEnrollmentResponseDto updatePlacement(final int placementId, final UpdateTrainingEnrollmentDto dto) {
        TrainingEnrollment placement = enrollmentRepository.findByIdAndDeletedFalse(placementId)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        access.requireLiveEnrollment(placement.getEnrollmentId());

        if (dto.getPathway() != null) placement.setPathway(TrainingEnrollmentMapper.normalizePathway(dto.getPathway()));
        if (dto.getPartnerInstitutionId() != null && !dto.getPartnerInstitutionId().equals(placement.getPartnerInstitutionId())) {
            requireActiveInstitution(dto.getPartnerInstitutionId());
            placement.setPartnerInstitutionId(dto.getPartnerInstitutionId());
            placement.setInstitutionName(null);
        }
        if (dto.getTrainerProfessionalId() != null && !dto.getTrainerProfessionalId().equals(placement.getTrainerProfessionalId())) {
            requireAssignableTrainer(dto.getTrainerProfessionalId());
            placement.setTrainerProfessionalId(dto.getTrainerProfessionalId());
        }
        if (dto.getCourseName() != null) placement.setCourseName(trimToNull(dto.getCourseName()));
        if (dto.getStartDate() != null) placement.setStartDate(dto.getStartDate());
        if (dto.getCompletionDate() != null) placement.setCompletionDate(dto.getCompletionDate());
        if (dto.getTrainingStatus() != null) placement.setTrainingStatus(TrainingEnrollmentMapper.normalizeTrainingStatus(dto.getTrainingStatus()));
        if (dto.getCurrentWorkStatus() != null) placement.setCurrentWorkStatus(TrainingRules.normalizeWorkStatus(dto.getCurrentWorkStatus()));
        if (dto.getWorkstation() != null) placement.setWorkstation(trimToNull(dto.getWorkstation()));

        TrainingRules.validateLifecycle(placement);
        enrollmentRepository.saveAndFlush(placement);
        log.info("[WEE][Training] placement updated: placementId={}, trainingStatus={}", placementId, placement.getTrainingStatus());
        return response(placement);
    }

    private void requireActiveInstitution(final Integer institutionId) {
        if (institutionId != null && !institutionService.isActive(institutionId)) {
            throw ValidationException.field("partnerInstitutionId", "Choose an active partner institution.");
        }
    }

    private void requireAssignableTrainer(final Integer professionalId) {
        if (professionalId != null) {
            assigneeService.requireAssignable("trainerProfessionalId", access.requireWeePillarId(),
                    AssigneeRole.TRAINER, PersonKind.PROFESSIONAL, professionalId);
        }
    }

    private TrainingEnrollmentResponseDto response(final TrainingEnrollment placement) {
        Map<Integer, String> names = placement.getPartnerInstitutionId() == null ? Map.of()
                : institutionService.findNames(List.of(placement.getPartnerInstitutionId()));
        String institutionName = placement.getInstitutionName();
        if (institutionName == null && placement.getPartnerInstitutionId() != null) {
            institutionName = names.get(placement.getPartnerInstitutionId());
        }
        return enrollmentMapper.toDto(placement, institutionName);
    }
}

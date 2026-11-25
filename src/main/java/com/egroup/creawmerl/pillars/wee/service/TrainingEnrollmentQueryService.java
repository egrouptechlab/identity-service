package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.service.WeeEnrollmentAccess;
import com.egroup.creawmerl.pillars.wee.dto.RecentTrainingDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingEnrollmentFiltersDto;
import com.egroup.creawmerl.pillars.wee.dto.TrainingEnrollmentResponseDto;
import com.egroup.creawmerl.pillars.wee.mapper.TrainingEnrollmentMapper;
import com.egroup.creawmerl.pillars.wee.model.TrainingEnrollment;
import com.egroup.creawmerl.pillars.wee.repository.TrainingEnrollmentRepository;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Reads WEE training placements for the portal. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TrainingEnrollmentQueryService {

    private static final String ONGOING = "ongoing";
    private static final String COMPLETED = "completed";

    private final TrainingEnrollmentRepository enrollmentRepository;
    private final LiveEnrollmentService liveEnrollmentService;
    private final WeeEnrollmentAccess access;
    private final PartnerInstitutionService institutionService;
    private final TrainingEnrollmentMapper enrollmentMapper;

    public PaginatedResponseDto<TrainingEnrollmentResponseDto> listPlacements(final TrainingEnrollmentFiltersDto filters) {
        List<Integer> weeEnrollmentIds = liveEnrollmentService.findLiveParticipantEnrollmentIds(
                access.requireWeePillarId());
        if (weeEnrollmentIds.isEmpty()) return PaginatedResponseDto.of(List.of(), filters.getPage(), filters.getPageSize());
        Page<TrainingEnrollment> page = enrollmentRepository.findWithFilters(filters, weeEnrollmentIds, filters.toPageable());
        Map<Integer, String> institutionNames = institutionService.findNames(page.getContent().stream()
                .map(TrainingEnrollment::getPartnerInstitutionId).filter(java.util.Objects::nonNull).toList());
        return PaginatedResponseDto.from(page, placement -> {
            String institutionName = placement.getInstitutionName();
            if (institutionName == null && placement.getPartnerInstitutionId() != null) {
                institutionName = institutionNames.get(placement.getPartnerInstitutionId());
            }
            return enrollmentMapper.toDto(placement, institutionName);
        });
    }

    /**
     * A participant's skills trainings for rating over the channels: live placements still ongoing, or completed
     * on or after {@code since}. No permission is checked here: the channel API serves the participant's own.
     */
    public List<RecentTrainingDto> findRecentTrainings(final Collection<Integer> enrollmentIds, final LocalDate since) {
        return enrollmentIds.stream()
                .flatMap(enrollmentId -> enrollmentRepository.findByEnrollmentIdAndDeletedFalseOrderByIdDesc(enrollmentId).stream())
                .filter(TrainingEnrollment::isActive)
                .filter(placement -> ONGOING.equals(placement.getTrainingStatus())
                        || COMPLETED.equals(placement.getTrainingStatus()) && placement.getCompletionDate() != null
                        && !placement.getCompletionDate().isBefore(since))
                .map(enrollmentMapper::toRecentDto)
                .toList();
    }

    public TrainingEnrollmentResponseDto getPlacement(final int placementId) {
        TrainingEnrollment placement = enrollmentRepository.findByIdAndDeletedFalse(placementId)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        access.requireLiveEnrollment(placement.getEnrollmentId());
        String institutionName = placement.getInstitutionName();
        if (institutionName == null && placement.getPartnerInstitutionId() != null) {
            institutionName = institutionService.findNames(List.of(placement.getPartnerInstitutionId()))
                    .get(placement.getPartnerInstitutionId());
        }
        return enrollmentMapper.toDto(placement, institutionName);
    }
}

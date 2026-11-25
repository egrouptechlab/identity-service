package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.GraduationFiltersDto;
import com.egroup.creawmerl.pillars.wee.dto.GraduationResponseDto;
import com.egroup.creawmerl.pillars.wee.mapper.BdsMapper;
import com.egroup.creawmerl.pillars.wee.model.WeeGraduation;
import com.egroup.creawmerl.pillars.wee.repository.WeeGraduationRepository;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/** Reads WEE graduations for the portal: the list a pillar lead approves from, and one graduation. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GraduationQueryService {

    private final WeeGraduationRepository graduationRepository;
    private final LiveEnrollmentService liveEnrollments;
    private final ParticipantDirectoryService participantDirectory;
    private final UserDirectoryService userDirectoryService;
    private final BdsMapper bdsMapper;

    /** A page of graduations, by optional status, in id order. */
    public PaginatedResponseDto<GraduationResponseDto> listGraduations(final GraduationFiltersDto filters) {
        Page<WeeGraduation> page = graduationRepository.findWithFilters(filters, filters.toPageable());
        List<GraduationResponseDto> items = toDtos(page.getContent());
        return new PaginatedResponseDto<>(items, page.getNumber() + 1, page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    /** One graduation; 404 when missing or deleted. */
    public GraduationResponseDto getGraduation(final int graduationId) {
        return toDto(findGraduation(graduationId));
    }

    /** A graduation that isn't deleted, or 404. */
    WeeGraduation findGraduation(final int graduationId) {
        return graduationRepository.findByIdAndDeletedFalse(graduationId).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    GraduationResponseDto toDto(final WeeGraduation graduation) {
        return toDtos(List.of(graduation)).getFirst();
    }

    private List<GraduationResponseDto> toDtos(final List<WeeGraduation> graduations) {
        Map<Integer, Integer> participantIds = liveEnrollments.findParticipantIds(graduations.stream().map(WeeGraduation::getEnrollmentId).toList());
        Map<Integer, String> participantNames = participantDirectory.findParticipantNames(participantIds.values().stream().distinct().toList());
        Map<Integer, String> userNames = userDirectoryService.findFullNames(graduations.stream()
                .flatMap(graduation -> Stream.of(graduation.getRecommendedBy(), graduation.getApprovedBy()))
                .filter(Objects::nonNull).distinct().toList());
        return graduations.stream()
                .map(graduation -> bdsMapper.toDto(graduation, participantIds.get(graduation.getEnrollmentId()), participantNames, userNames))
                .toList();
    }
}

package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackFiltersDto;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackNamesDto;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackPageResponseDto;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackQuery;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackResponseDto;
import com.egroup.creawmerl.platform.feedback.mapper.FeedbackMapper;
import com.egroup.creawmerl.platform.feedback.model.Feedback;
import com.egroup.creawmerl.platform.feedback.model.FeedbackFollowUp;
import com.egroup.creawmerl.platform.feedback.model.FollowUpStatus;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackFollowUpRepository;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackRepository;
import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.participants.dto.ParticipantEnrolmentDto;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.egroup.creawmerl.shared.util.CollectionUtils.distinctNonNullValues;

/**
 * Reads feedback for the portal: the list (newest first), one piece of feedback, and the names each
 * shows. Lists and reads cover only what {@link FeedbackAccess} lets the caller see.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FeedbackQueryService {

    /** Business dates (the list's {@code from} and {@code to}) are days in Nairobi. */
    static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");
    /** Stands in for "none" in an {@code in} list, which can't be empty; ids are positive. */
    static final Set<Integer> NO_IDS = Set.of(0);

    private final FeedbackRepository feedbackRepository;
    private final FeedbackFollowUpRepository followUpRepository;
    private final FeedbackAccess access;
    private final LiveEnrollmentService liveEnrollments;
    private final ParticipantDirectoryService participantDirectory;
    private final PillarService pillarService;
    private final PartnerInstitutionService partnerInstitutionService;
    private final LocationService locationService;
    private final UserDirectoryService userDirectoryService;
    private final FeedbackMapper feedbackMapper;

    /** A page of the caller's feedback, filtered, newest first, with the follow-up counts when {@code facet=followUpStatus}. */
    public FeedbackPageResponseDto listFeedback(final FeedbackFiltersDto filters) {
        boolean countFollowUps = wantsFollowUpFacet(filters.getFacet());
        requireOrdered(filters.getFrom(), filters.getTo());
        PillarScope scope = access.findReadScope();
        FeedbackQuery query = new FeedbackQuery(scope.all(), orNobody(scope.pillarIds()), filters.getType(), filters.getChannel(),
                filters.getPillarId(), filters.getFollowUpStatus() == null ? null : filters.getFollowUpStatus().name(),
                filters.isAssignedToMe() ? CurrentUser.requireId() : null, filters.getPartnerInstitutionId(), filters.getCountyId(),
                filters.getIdentifiedBy(), startOf(filters.getFrom()), endOf(filters.getTo()),
                filters.hasSearch() ? filters.getSearch().toUpperCase(Locale.ROOT) : null);
        Page<Feedback> page = feedbackRepository.findVisible(query, PageRequest.of(filters.getPage() - 1, filters.getPageSize(),
                Sort.by(Sort.Order.desc("submittedAt"), Sort.Order.desc("id"))));
        return FeedbackPageResponseDto.builder()
                .items(toResponseDtos(page.getContent()))
                .page(page.getNumber() + 1)
                .pageSize(page.getSize())
                .totalItems(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .facets(countFollowUps ? Map.of(FeedbackFiltersDto.FOLLOW_UP_STATUS_FACET, countByFollowUpStatus(query)) : null)
                .build();
    }

    /** One piece of feedback; 404 when missing, deleted or outside the caller's pillars. */
    public FeedbackResponseDto getFeedback(final int feedbackId) {
        return toResponseDto(findVisibleFeedback(feedbackId));
    }

    /** Feedback the caller may read, or 404. */
    Feedback findVisibleFeedback(final int feedbackId) {
        Feedback feedback = feedbackRepository.findById(feedbackId).filter(found -> !found.isDeleted())
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        access.requireVisible(feedback);
        return feedback;
    }

    /** One piece of feedback as the portal reads it; also what a follow-up change returns. */
    FeedbackResponseDto toResponseDto(final Feedback feedback) {
        return toResponseDtos(List.of(feedback)).getFirst();
    }

    /** 422 when {@code from} is after {@code to}. */
    static void requireOrdered(final LocalDate from, final LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw ValidationException.field("from", "The start date must be on or before the end date.");
        }
    }

    /** The first instant of a Nairobi day; {@code null} for no bound. */
    static Instant startOf(final LocalDate day) {
        return day == null ? null : day.atStartOfDay(NAIROBI).toInstant();
    }

    /** The first instant after a Nairobi day, so the day is included; {@code null} for no bound. */
    static Instant endOf(final LocalDate day) {
        return day == null ? null : day.plusDays(1).atStartOfDay(NAIROBI).toInstant();
    }

    static Collection<Integer> orNobody(final Collection<Integer> ids) {
        return ids.isEmpty() ? NO_IDS : ids;
    }

    private List<FeedbackResponseDto> toResponseDtos(final List<Feedback> feedback) {
        if (feedback.isEmpty()) return List.of();
        Map<Integer, FeedbackFollowUp> followUps = followUpRepository.findByFeedbackIdIn(feedback.stream().map(Feedback::getId).toList())
                .stream().collect(Collectors.toMap(FeedbackFollowUp::getFeedbackId, Function.identity()));
        FeedbackNamesDto names = findNames(feedback, followUps.values());
        return feedback.stream().map(row -> feedbackMapper.toResponseDto(row, followUps.get(row.getId()), names)).toList();
    }

    /** Every name a page shows, looked up once; participant names only for participants the caller may read. */
    private FeedbackNamesDto findNames(final List<Feedback> feedback, final Collection<FeedbackFollowUp> followUps) {
        List<Integer> participantIds = distinctNonNullValues(feedback, Feedback::getParticipantId);
        List<Integer> userIds = followUps.stream().flatMap(followUp -> Stream.of(followUp.getAssignedTo(), followUp.getLastHandledBy()))
                .filter(Objects::nonNull).distinct().toList();
        return new FeedbackNamesDto(
                findReadableParticipantNames(participantIds),
                pillarService.findNamesById(),
                partnerInstitutionService.findNames(distinctNonNullValues(feedback, Feedback::getPartnerInstitutionId)),
                locationService.findCountyNames(distinctNonNullValues(feedback, Feedback::getCountyId)),
                userIds.isEmpty() ? Map.of() : userDirectoryService.findFullNames(userIds));
    }

    private Map<Integer, String> findReadableParticipantNames(final List<Integer> participantIds) {
        if (participantIds.isEmpty()) return Map.of();
        PillarScope scope = access.findParticipantScope();
        Map<Integer, List<ParticipantEnrolmentDto>> enrolments = liveEnrollments.findLiveEnrolments(participantIds);
        List<Integer> readable = participantIds.stream()
                .filter(id -> access.canReadParticipant(scope, enrolments.get(id))).toList();
        return readable.isEmpty() ? Map.of() : participantDirectory.findParticipantNames(readable);
    }

    /** Every follow-up status with its count, zero included. */
    private Map<String, Long> countByFollowUpStatus(final FeedbackQuery query) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (FollowUpStatus status : FollowUpStatus.values()) {
            counts.put(status.name(), 0L);
        }
        for (Object[] row : feedbackRepository.countVisibleByFollowUpStatus(query)) {
            counts.put((String) row[0], (Long) row[1]);
        }
        return counts;
    }

    private static boolean wantsFollowUpFacet(final String facet) {
        if (facet == null || facet.isBlank()) return false;
        if (!FeedbackFiltersDto.FOLLOW_UP_STATUS_FACET.equals(facet.trim())) {
            throw ValidationException.field("facet", "Use followUpStatus.");
        }
        return true;
    }
}

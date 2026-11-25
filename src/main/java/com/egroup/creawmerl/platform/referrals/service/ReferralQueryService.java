package com.egroup.creawmerl.platform.referrals.service;

import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.pipeline.dto.StageResponseDto;
import com.egroup.creawmerl.platform.pipeline.service.PipelineService;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.platform.referrals.dto.FieldReferralResponseDto;
import com.egroup.creawmerl.platform.referrals.dto.NamedItemDto;
import com.egroup.creawmerl.platform.referrals.dto.ReferralDestinationsDto;
import com.egroup.creawmerl.platform.referrals.dto.ReferralFiltersDto;
import com.egroup.creawmerl.platform.referrals.dto.ReferralNamesDto;
import com.egroup.creawmerl.platform.referrals.dto.ReferralOriginDto;
import com.egroup.creawmerl.platform.referrals.dto.ReferralPageResponseDto;
import com.egroup.creawmerl.platform.referrals.dto.ReferralResponseDto;
import com.egroup.creawmerl.platform.referrals.mapper.ReferralMapper;
import com.egroup.creawmerl.platform.referrals.model.Referral;
import com.egroup.creawmerl.platform.referrals.model.ReferralStatus;
import com.egroup.creawmerl.platform.referrals.repository.ReferralRepository;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.dto.ReferenceListItemResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.egroup.creawmerl.shared.util.CollectionUtils.distinctNonNullValues;

/**
 * Reads referrals for both clients: the portal's list and one referral, the field app's list for a
 * participant, and the catalogs the portal's create form uses (where a referral may start and go). Lists
 * cover only referrals whose from- or to-pillar the caller may read ({@link ReferralAccess}).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReferralQueryService {

    /** The most origins the catalog returns. */
    private static final int MAX_ORIGINS = 100;
    /** Stands in for "none" in an {@code in} list, which can't be empty; ids are positive. */
    private static final Set<Integer> NO_IDS = Set.of(0);

    private final ReferralRepository referralRepository;
    private final ReferralAccess access;
    private final PermissionEvaluator permissionEvaluator;
    private final LiveEnrollmentService liveEnrollments;
    private final ParticipantDirectoryService participantDirectory;
    private final PillarService pillarService;
    private final PipelineService pipelineService;
    private final ProjectService projectService;
    private final PartnerInstitutionService partnerInstitutionService;
    private final UserDirectoryService userDirectoryService;
    private final ReferralMapper referralMapper;

    /** A page of the caller's referrals, filtered, in id order, with the status counts when {@code facet=status}; 422 for another facet. */
    public ReferralPageResponseDto listReferrals(final ReferralFiltersDto filters) {
        boolean countStatuses = wantsStatusFacet(filters.getFacet());
        Collection<Integer> enrollmentIds = filters.hasSearch() ? findEnrollmentIdsMatching(filters.getSearch()) : NO_IDS;
        String status = filters.getStatus() == null ? null : filters.getStatus().name();
        PillarScope scope = access.findViewScope();
        Page<Referral> page = referralRepository.findVisible(scope.all(), orNobody(scope.pillarIds()), status, !filters.hasSearch(),
                enrollmentIds, filters.toPageable());
        return ReferralPageResponseDto.builder()
                .items(toResponseDtos(page.getContent()))
                .page(page.getNumber() + 1)
                .pageSize(page.getSize())
                .totalItems(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .facets(countStatuses ? Map.of(ReferralFiltersDto.STATUS_FACET, countByStatus(scope, !filters.hasSearch(), enrollmentIds)) : null)
                .build();
    }

    /** One referral; 404 when missing, deleted or outside the caller's pillars. */
    public ReferralResponseDto getReferral(final int referralId) {
        Referral referral = findReferral(referralId);
        access.requireVisible(referral);
        return toResponseDto(referral);
    }

    /** The participant's referrals the caller may view, newest first (the field app). */
    public PaginatedResponseDto<FieldReferralResponseDto> listParticipantReferrals(final int participantId, final FiltersDto filters) {
        Set<Integer> enrollmentIds = liveEnrollments.findEnrollmentIdsOf(List.of(participantId));
        PillarScope scope = access.findViewScope();
        Page<Referral> page = referralRepository.findVisible(scope.all(), orNobody(scope.pillarIds()), null, false, orNobody(enrollmentIds),
                PageRequest.of(filters.getPage() - 1, filters.getPageSize(), Sort.by(Sort.Order.desc("referredAt"), Sort.Order.desc("id"))));
        ReferralNamesDto names = findNames(page.getContent());
        return PaginatedResponseDto.from(page, referral -> referralMapper.toFieldDto(referral, names));
    }

    /**
     * Enrolments the caller may refer from: live participant enrolments in pillars where they hold both
     * {@code PARTICIPANT_WRITE} and {@code PARTICIPANT_READ}, matching {@code search} on the participant,
     * newest first, at most 100.
     */
    public List<ReferralOriginDto> listOrigins(final String search) {
        PillarScope create = permissionEvaluator.findPillarsWith(PermissionCode.PARTICIPANT_WRITE);
        PillarScope view = access.findViewScope();
        Set<Integer> participantIds = search == null || search.isBlank() ? null : participantDirectory.findParticipantIdsMatching(search);
        List<LiveEnrollmentDto> origins = liveEnrollments.listLiveEnrollments(create.all() && view.all(), intersect(create, view),
                participantIds, MAX_ORIGINS);
        Map<Integer, String> names = participantDirectory.findParticipantNames(origins.stream().map(LiveEnrollmentDto::participantId).distinct().toList());
        return origins.stream().map(origin -> referralMapper.toOriginDto(origin, names.get(origin.participantId()))).toList();
    }

    /** The active pillars a referral may go to, and the active partner institutions, by name. */
    public ReferralDestinationsDto getDestinations() {
        List<Integer> pillarIds = pillarService.findActivePillarIds().stream().sorted().toList();
        List<NamedItemDto> institutions = partnerInstitutionService.listOptions().stream()
                .filter(ReferenceListItemResponseDto::isActive).map(option -> new NamedItemDto(option.getId(), option.getLabel())).toList();
        return new ReferralDestinationsDto(pillarIds, institutions);
    }

    /** A referral that isn't deleted, or 404. */
    Referral findReferral(final int referralId) {
        return referralRepository.findById(referralId).filter(found -> !found.isDeleted())
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** One referral as the portal reads it; also what the portal's writes return. */
    ReferralResponseDto toResponseDto(final Referral referral) {
        return toResponseDtos(List.of(referral)).getFirst();
    }

    /** One referral as the field app reads it; also what the field create returns. */
    FieldReferralResponseDto toFieldDto(final Referral referral) {
        return referralMapper.toFieldDto(referral, findNames(List.of(referral)));
    }

    private List<ReferralResponseDto> toResponseDtos(final List<Referral> referrals) {
        ReferralNamesDto names = findNames(referrals);
        return referrals.stream().map(referral -> referralMapper.toResponseDto(referral, names)).toList();
    }

    /** Every name a page of referrals shows, looked up once. */
    private ReferralNamesDto findNames(final List<Referral> referrals) {
        Map<Integer, Integer> participantIds = liveEnrollments.findParticipantIds(distinctNonNullValues(referrals, Referral::getEnrollmentId));
        List<Integer> stageIds = distinctNonNullValues(referrals, Referral::getFromStageId);
        List<Integer> userIds = referrals.stream().flatMap(referral -> Stream.of(referral.getReferredBy(), referral.getRespondedBy()))
                .filter(Objects::nonNull).distinct().toList();
        return ReferralNamesDto.builder()
                .participantIds(participantIds)
                .participantNames(participantDirectory.findParticipantNames(participantIds.values().stream().distinct().toList()))
                .pillarNames(pillarService.findNamesById())
                .stageNames(stageIds.isEmpty() ? Map.of() : pipelineService.findStages(stageIds).values().stream()
                        .collect(Collectors.toMap(StageResponseDto::id, StageResponseDto::name)))
                .projectNames(projectService.findNames(distinctNonNullValues(referrals, Referral::getToProjectId)))
                .institutionNames(partnerInstitutionService.findNames(distinctNonNullValues(referrals, Referral::getToPartnerInstitutionId)))
                .userNames(userDirectoryService.findFullNames(userIds))
                .build();
    }

    /** The enrolments of participants whose name or CREAW ID matches; "none" when nobody does. */
    private Collection<Integer> findEnrollmentIdsMatching(final String search) {
        return orNobody(liveEnrollments.findEnrollmentIdsOf(participantDirectory.findParticipantIdsMatching(search)));
    }

    /** Every status with its count, zero included. */
    private Map<String, Long> countByStatus(final PillarScope scope, final boolean anyEnrollment, final Collection<Integer> enrollmentIds) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (ReferralStatus status : ReferralStatus.values()) {
            counts.put(status.name(), 0L);
        }
        for (Object[] row : referralRepository.countVisibleByStatus(scope.all(), orNobody(scope.pillarIds()), anyEnrollment, enrollmentIds)) {
            counts.put((String) row[0], (Long) row[1]);
        }
        return counts;
    }

    private static boolean wantsStatusFacet(final String facet) {
        if (facet == null || facet.isBlank()) return false;
        if (!ReferralFiltersDto.STATUS_FACET.equals(facet.trim())) {
            throw ValidationException.field("facet", "Use status.");
        }
        return true;
    }

    private static Collection<Integer> orNobody(final Collection<Integer> ids) {
        return ids.isEmpty() ? NO_IDS : ids;
    }

    /** The pillars both scopes cover; with one of them everywhere, the other's pillars. */
    private static Set<Integer> intersect(final PillarScope first, final PillarScope second) {
        if (first.all()) return second.pillarIds();
        if (second.all()) return first.pillarIds();
        Set<Integer> both = new HashSet<>(first.pillarIds());
        both.retainAll(second.pillarIds());
        return both;
    }
}

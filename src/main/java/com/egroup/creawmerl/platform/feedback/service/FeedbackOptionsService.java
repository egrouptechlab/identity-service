package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.pillars.vawg.dto.VawgServiceItemDto;
import com.egroup.creawmerl.pillars.vawg.service.VawgServiceHistoryQueryService;
import com.egroup.creawmerl.pillars.wee.dto.RecentTrainingDto;
import com.egroup.creawmerl.pillars.wee.service.TrainingEnrollmentQueryService;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.feedback.config.FeedbackChannelProperties;
import com.egroup.creawmerl.platform.feedback.dto.CallerContextDto;
import com.egroup.creawmerl.platform.feedback.dto.CallerSession;
import com.egroup.creawmerl.platform.feedback.dto.ChannelProgrammeItemDto;
import com.egroup.creawmerl.platform.feedback.dto.ChannelRef;
import com.egroup.creawmerl.platform.feedback.dto.ChannelSessionItemDto;
import com.egroup.creawmerl.platform.feedback.mapper.FeedbackChannelMapper;
import com.egroup.creawmerl.platform.feedback.model.FeedbackSubject;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackRepository;
import com.egroup.creawmerl.platform.participants.dto.ParticipantEnrolmentDto;
import com.egroup.creawmerl.platform.participants.service.participant.CallerIdentificationService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.programmes.dto.AttendedSessionDto;
import com.egroup.creawmerl.platform.programmes.dto.ChannelGroupDto;
import com.egroup.creawmerl.platform.programmes.service.ProgrammeChannelQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * A caller's context for the channels service: the programmes they can give feedback on (live enrolments and
 * current groups) and what they can rate (sessions they attended, skills trainings and VAWG services from the
 * last {@code contextDays} days that they haven't rated yet), at most {@code contextMaxItems} each, newest first.
 *
 * <p>Every item carries an opaque ref, kept for this caller only, and a neutral {@code labelCode} from
 * configuration: a VAWG item is always {@code VAWG_SUPPORT} or {@code VAWG_PROGRAMME}; a group, or a session in
 * one, uses {@code GROUP_<type>} when configured, else its pillar's {@code _GROUP} or {@code _SESSION} label; an
 * enrolment uses its pillar's {@code _PROGRAMME} label. A pillar with no label (WROS) is left out. Items also carry
 * their names, types, topic, date and status (decided 2026-11-08): the channels service decides what a screen
 * shows. Notes, outcomes and other people's names never leave the owning modules.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FeedbackOptionsService {

    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");
    private static final String VAWG = "VAWG";
    private static final String WEE = "WEE";
    private static final String VAWG_PROGRAMME = "VAWG_PROGRAMME";
    private static final String VAWG_SUPPORT = "VAWG_SUPPORT";
    private static final String WEE_TRAINING = "WEE_TRAINING";

    private final CallerTokenService callerTokens;
    private final CallerIdentificationService callerIdentification;
    private final LiveEnrollmentService liveEnrollmentService;
    private final PillarService pillarService;
    private final ProgrammeChannelQueryService programmeQuery;
    private final TrainingEnrollmentQueryService trainingQuery;
    private final VawgServiceHistoryQueryService vawgQuery;
    private final FeedbackRepository feedbackRepository;
    private final FeedbackChannelMapper mapper;
    private final FeedbackChannelProperties properties;
    private final Clock clock;

    /** An item that can be rated, before its ref is issued, so only the items kept get one. */
    private record Candidate(LocalDate date, ChannelRef ref, Function<String, ChannelSessionItemDto> toItem) {
    }

    /** @throws com.egroup.creawmerl.shared.exception.NotFoundException 404 for an unknown or expired caller token */
    public CallerContextDto buildContext(final String token) {
        CallerSession caller = callerTokens.require(token);
        int participantId = caller.participantId();
        LocalDate since = LocalDate.now(clock.withZone(NAIROBI)).minusDays(properties.contextDays());
        Map<Integer, String> pillarCodes = pillarService.findCodesById();
        List<ParticipantEnrolmentDto> enrolments = liveEnrollmentService.findLiveEnrolments(List.of(participantId))
                .getOrDefault(participantId, List.of());
        Map<String, ChannelRef> refs = new HashMap<>();

        List<ChannelProgrammeItemDto> programmes = programmesOf(token, participantId, enrolments, pillarCodes, refs);
        List<ChannelSessionItemDto> sessions = sessionsOf(participantId, since, enrolments, pillarCodes).stream()
                .sorted(Comparator.comparing(Candidate::date, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(properties.contextMaxItems())
                .map(candidate -> candidate.toItem().apply(issueRef(token, candidate.ref(), refs)))
                .toList();

        callerTokens.addRefs(token, refs);
        log.debug("[CHANNEL][Context] context built: programmes={}, sessions={}", programmes.size(), sessions.size());
        return new CallerContextDto(callerIdentification.findCountyId(participantId).orElse(null), programmes, sessions, clock.instant());
    }

    private List<ChannelProgrammeItemDto> programmesOf(final String token, final int participantId, final List<ParticipantEnrolmentDto> enrolments,
                                                       final Map<Integer, String> pillarCodes, final Map<String, ChannelRef> refs) {
        Map<Integer, String> pillarNames = pillarService.findNamesById();
        List<ChannelProgrammeItemDto> programmes = new ArrayList<>();
        for (ParticipantEnrolmentDto enrolment : enrolments) {
            String pillarCode = pillarCodes.get(enrolment.getPillarId());
            String label = configured(pillarCode + "_PROGRAMME");
            if (label == null) continue;
            if (programmes.size() == properties.contextMaxItems()) break;
            String ref = issueRef(token, ChannelRef.enrolment(enrolment.getId(), enrolment.getPillarId()), refs);
            programmes.add(mapper.toProgrammeItem(ref, enrolment, pillarCode, pillarNames.get(enrolment.getPillarId()), label));
        }
        for (ChannelGroupDto group : programmeQuery.findCurrentGroups(participantId)) {
            String pillarCode = pillarCodes.get(group.pillarId());
            String label = VAWG.equals(pillarCode) ? VAWG_PROGRAMME : groupLabel(pillarCode, group.typeCode());
            if (label == null) continue;
            if (programmes.size() == properties.contextMaxItems()) break;
            programmes.add(mapper.toProgrammeItem(issueRef(token, ChannelRef.group(group.groupId(), group.pillarId()), refs), group, pillarCode, label));
        }
        return programmes;
    }

    private List<Candidate> sessionsOf(final int participantId, final LocalDate since, final List<ParticipantEnrolmentDto> enrolments,
                                       final Map<Integer, String> pillarCodes) {
        Set<String> rated = feedbackRepository.findRatedSubjects(participantId).stream()
                .map(subject -> subject.subjectType() + ":" + subject.subjectId()).collect(Collectors.toSet());
        List<Candidate> candidates = new ArrayList<>();
        for (AttendedSessionDto session : programmeQuery.findAttendedSessions(participantId, since)) {
            String pillarCode = pillarCodes.get(session.pillarId());
            String label = sessionLabel(pillarCode, session);
            if (label == null) continue;
            candidates.add(new Candidate(session.date(),
                    ChannelRef.subject(FeedbackSubject.ACTIVITY_SESSION, session.id(), session.pillarId(), session.enrollmentId(), session.groupId()),
                    ref -> mapper.toSessionItem(ref, session, pillarCode, label)));
        }
        for (RecentTrainingDto training : trainingQuery.findRecentTrainings(enrolmentIdsIn(WEE, enrolments, pillarCodes), since)) {
            candidates.add(new Candidate(training.startDate(),
                    ChannelRef.subject(FeedbackSubject.TRAINING_ENROLLMENT, training.id(), pillarIdOf(WEE, pillarCodes), training.enrollmentId(), null),
                    ref -> mapper.toSessionItem(ref, training, WEE_TRAINING)));
        }
        for (VawgServiceItemDto service : vawgQuery.findRecentServices(enrolmentIdsIn(VAWG, enrolments, pillarCodes), since)) {
            candidates.add(new Candidate(service.date(),
                    ChannelRef.subject(FeedbackSubject.valueOf(service.kind().name()), service.id(), pillarIdOf(VAWG, pillarCodes),
                            service.enrollmentId(), null),
                    ref -> mapper.toSessionItem(ref, service, VAWG_SUPPORT)));
        }
        return candidates.stream()
                .filter(candidate -> !rated.contains(candidate.ref().subjectType() + ":" + candidate.ref().id()))
                .toList();
    }

    private String sessionLabel(final String pillarCode, final AttendedSessionDto session) {
        if (VAWG.equals(pillarCode)) return VAWG_SUPPORT;
        return session.groupId() != null ? groupLabel(pillarCode, session.groupTypeCode()) : configured(pillarCode + "_SESSION");
    }

    /** {@code GROUP_<type>} when configured, otherwise the pillar's group label; {@code null} when neither is. */
    private String groupLabel(final String pillarCode, final String typeCode) {
        String byType = typeCode == null ? null : configured("GROUP_" + typeCode);
        return byType != null ? byType : configured(pillarCode + "_GROUP");
    }

    private String configured(final String labelCode) {
        return properties.labels().containsKey(labelCode) ? labelCode : null;
    }

    private String issueRef(final String token, final ChannelRef ref, final Map<String, ChannelRef> refs) {
        String issued = callerTokens.refFor(token, ref);
        refs.put(issued, ref);
        return issued;
    }

    private static Set<Integer> enrolmentIdsIn(final String pillarCode, final List<ParticipantEnrolmentDto> enrolments,
                                               final Map<Integer, String> pillarCodes) {
        return enrolments.stream().filter(enrolment -> pillarCode.equals(pillarCodes.get(enrolment.getPillarId())))
                .map(ParticipantEnrolmentDto::getId).collect(Collectors.toSet());
    }

    private static Integer pillarIdOf(final String pillarCode, final Map<Integer, String> pillarCodes) {
        return pillarCodes.entrySet().stream().filter(entry -> pillarCode.equals(entry.getValue()))
                .map(Map.Entry::getKey).findFirst().orElse(null);
    }
}

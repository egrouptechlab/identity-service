package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.feedback.config.FeedbackProperties;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackReceiptDto;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackSubmissionDto;
import com.egroup.creawmerl.platform.feedback.model.Feedback;
import com.egroup.creawmerl.platform.feedback.model.FeedbackFollowUp;
import com.egroup.creawmerl.platform.feedback.model.FeedbackSubject;
import com.egroup.creawmerl.platform.feedback.model.FeedbackType;
import com.egroup.creawmerl.platform.feedback.model.IdentifiedBy;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackFollowUpRepository;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackRepository;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/**
 * Saves participant feedback from any channel, with every rule that doesn't need the caller resolved (the
 * channel API resolves the caller and the subject first). Every pillar is accepted, VAWG included (its
 * counselling, mediation and court sessions and legal cases can be rated); each row is narrowed to its
 * pillar's readers. A repeated submission saves nothing; problem reports and call-back requests start a follow-up.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FeedbackService {

    private static final String REPLACED = "Replaced by a newer rating.";
    /** The schema's default for {@code feedback.language}, used when a channel sends none. */
    private static final String DEFAULT_LANGUAGE = "en";
    private static final Pattern REFERENCE = Pattern.compile("[A-Z0-9]{4,12}");
    private static final Pattern PHONE = Pattern.compile(ValidationPatterns.PHONE);
    private static final int MIN_RATING = 1;
    private static final int MAX_RATING = 5;

    private final FeedbackRepository feedbackRepository;
    private final FeedbackFollowUpRepository followUpRepository;
    private final PillarService pillarService;
    private final PartnerInstitutionService partnerInstitutionService;
    private final FeedbackProperties properties;

    /**
     * Saves one finished flow and returns its reference; a submission already saved (same
     * {@code sourceRef}) returns the first one's and saves nothing. 422 for a rule it breaks, naming the
     * field; 422 {@code DUPLICATE} on {@code reference} when another submission already uses it.
     * {@code operation} is the channel's operation name ({@code ussd/session-rating}), stored as the audit
     * rows' {@code endpoint}.
     */
    @Auditable(payloadIndex = 0, endpointIndex = 1)
    @Transactional
    public FeedbackReceiptDto submit(final FeedbackSubmissionDto submission, final String operation) {
        requireText(submission.getSourceRef(), "sourceRef");
        Optional<Feedback> earlier = feedbackRepository.findBySourceRef(submission.getSourceRef());
        if (earlier.isPresent()) {
            log.debug("[FEEDBACK][Replay] submission already saved: feedbackId={}", earlier.get().getId());
            return replayOf(earlier.get());
        }
        validate(submission);
        if (feedbackRepository.existsByReference(submission.getReference())) {
            throw ValidationException.duplicate("reference", "This reference is already used.");
        }
        Feedback feedback;
        try {
            replaceEarlierRating(submission);
            feedback = feedbackRepository.saveAndFlush(toFeedback(submission));
        } catch (DataIntegrityViolationException race) {
            return resolveRace(submission, race);
        }
        if (submission.getType().isFollowedUp()) {
            FeedbackFollowUp followUp = new FeedbackFollowUp();
            followUp.setFeedbackId(feedback.getId());
            followUpRepository.saveAndFlush(followUp);
        }
        log.info("[FEEDBACK][Submit] feedback saved: feedbackId={}, type={}, channel={}, identifiedBy={}",
                feedback.getId(), feedback.getFeedbackType(), feedback.getSourceChannel(), feedback.getIdentifiedBy());
        return new FeedbackReceiptDto(feedback.getId(), feedback.getReference(), false);
    }

    private void validate(final FeedbackSubmissionDto submission) {
        requireText(submission.getReference(), "reference");
        if (!REFERENCE.matcher(submission.getReference()).matches()) {
            throw ValidationException.field("reference", "Use 4 to 12 capital letters or digits.");
        }
        requirePresent(submission.getType(), "type");
        requirePresent(submission.getChannel(), "channel");
        requirePresent(submission.getIdentifiedBy(), "identifiedBy");
        requirePresent(submission.getSubmittedAt(), "submittedAt");
        validateCaller(submission);
        validateSubject(submission);
        validatePillar(submission);
        validateRating(submission);
        validateCategory(submission);
        validateAnswers(submission.getAnswers());
        validateComment(submission);
        validateCallback(submission);
        requireListed(submission.getLanguage(), properties.languages(), "language");
    }

    /** Anonymous means no participant, identified means one; types that list the caller's own programmes need one. */
    private static void validateCaller(final FeedbackSubmissionDto submission) {
        boolean anonymous = submission.getIdentifiedBy() == IdentifiedBy.NONE;
        if (anonymous != (submission.getParticipantId() == null)) {
            throw ValidationException.field("identifiedBy", "Anonymous feedback has no participant; identified feedback has one.");
        }
        if (submission.getType().isParticipantRequired() && anonymous) {
            throw ValidationException.field("participantId", "Only an identified participant can send this feedback.");
        }
    }

    /** What the feedback is about must suit its type: only a session rating names a subject, and it must. */
    private void validateSubject(final FeedbackSubmissionDto submission) {
        boolean namesSubject = submission.getSubjectType() != null || submission.getSubjectId() != null;
        if (submission.getType() != FeedbackType.SESSION_RATING && namesSubject) {
            throw ValidationException.field("subjectType", "Only a rating of a session, training or case names what it rates.");
        }
        switch (submission.getType()) {
            case SESSION_RATING -> {
                if (submission.getSubjectType() == null || submission.getSubjectId() == null) {
                    throw ValidationException.field("subjectType", "Say what is being rated.");
                }
            }
            case PROGRAMME_FEEDBACK -> {
                if (submission.getEnrollmentId() == null && submission.getProgrammeGroupId() == null) {
                    throw ValidationException.field("enrollmentId", "Choose the programme or group.");
                }
            }
            case FACILITY_EXPERIENCE -> requireActiveInstitution(submission.getPartnerInstitutionId());
            default -> {
                if (submission.getPartnerInstitutionId() != null) requireActiveInstitution(submission.getPartnerInstitutionId());
            }
        }
    }

    /**
     * A programme, group or rated subject needs its pillar, so the row is narrowed to that pillar's
     * readers; a subject that belongs to one pillar (VAWG sessions, WEE trainings) must be in it.
     */
    private void validatePillar(final FeedbackSubmissionDto submission) {
        boolean programmeLink = submission.getEnrollmentId() != null || submission.getProgrammeGroupId() != null
                || submission.getSubjectType() != null;
        if (submission.getPillarId() == null) {
            if (programmeLink) throw ValidationException.field("pillarId", "Say which pillar this belongs to.");
            return;
        }
        String pillarCode = pillarService.findCodesById().get(submission.getPillarId());
        if (pillarCode == null) {
            throw ValidationException.field("pillarId", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
        FeedbackSubject subject = submission.getSubjectType();
        if (subject != null && subject.pillarCode() != null && !subject.pillarCode().equals(pillarCode)) {
            throw ValidationException.field("subjectType", "This belongs to another pillar.");
        }
    }

    private static void validateRating(final FeedbackSubmissionDto submission) {
        Integer rating = submission.getRating();
        if (!submission.getType().isRated()) {
            if (rating != null) throw ValidationException.field("rating", "This feedback has no rating.");
            return;
        }
        if (rating == null || rating < MIN_RATING || rating > MAX_RATING) {
            throw ValidationException.field("rating", "Rate from 1 to 5.");
        }
    }

    private void validateCategory(final FeedbackSubmissionDto submission) {
        List<String> allowed = switch (submission.getType()) {
            case ACCESS_CHALLENGE -> properties.problemCategories();
            case FOLLOW_UP_REQUEST -> properties.contactReasons();
            default -> null;
        };
        if (allowed == null) {
            if (submission.getCategoryCode() != null) throw ValidationException.field("categoryCode", "This feedback has no category.");
            return;
        }
        requireText(submission.getCategoryCode(), "categoryCode");
        requireListed(submission.getCategoryCode(), allowed, "categoryCode");
    }

    private void validateAnswers(final Map<String, String> answers) {
        if (answers == null) return;
        answers.forEach((question, answer) -> {
            List<String> allowed = properties.answers().get(question);
            if (allowed == null || !allowed.contains(answer)) {
                throw ValidationException.field("answers", UserMessages.NOT_AN_ALLOWED_VALUE);
            }
        });
    }

    private void validateComment(final FeedbackSubmissionDto submission) {
        String comment = trimToNull(submission.getComment());
        Integer max = properties.commentMax().get(submission.getChannel().name().toLowerCase(Locale.ROOT));
        if (comment != null && max != null && comment.length() > max) {
            throw ValidationException.field("comment", "At most " + max + " characters.");
        }
    }

    /** Only followed-up feedback takes a call-back number, in phone format; it's checked even when it won't be kept. */
    private void validateCallback(final FeedbackSubmissionDto submission) {
        String phone = trimToNull(submission.getCallbackPhone());
        if (phone == null) return;
        if (!submission.getType().isFollowedUp()) {
            throw ValidationException.field("callbackPhone", "Only problem reports and call-back requests take a call-back number.");
        }
        if (!PHONE.matcher(phone).matches()) {
            throw ValidationException.field("callbackPhone", UserMessages.PHONE_FORMAT);
        }
        if (submission.getCallbackTime() != null) requireListed(submission.getCallbackTime(), properties.callbackTimes(), "callbackTime");
    }

    /** A newer rating of the same session or training by the same participant replaces the earlier one. */
    private void replaceEarlierRating(final FeedbackSubmissionDto submission) {
        if (submission.getType() != FeedbackType.SESSION_RATING) return;
        List<Feedback> earlier = feedbackRepository.findActiveRatings(submission.getParticipantId(), submission.getSubjectType(),
                submission.getSubjectId());
        if (earlier.isEmpty()) return;
        earlier.forEach(rating -> {
            rating.setStatus(RecordStatus.INACTIVE.name());
            rating.setStatusDescription(REPLACED);
        });
        feedbackRepository.saveAll(earlier);
    }

    private Feedback toFeedback(final FeedbackSubmissionDto submission) {
        boolean keepCallback = submission.isSafeToCall() && trimToNull(submission.getCallbackPhone()) != null;
        Feedback feedback = new Feedback();
        feedback.setReference(submission.getReference());
        feedback.setFeedbackType(submission.getType());
        feedback.setSourceChannel(submission.getChannel());
        feedback.setSourceMode(submission.getSourceMode());
        feedback.setSourceRef(submission.getSourceRef());
        feedback.setIdentifiedBy(submission.getIdentifiedBy());
        feedback.setParticipantId(submission.getParticipantId());
        feedback.setPillarId(submission.getPillarId());
        feedback.setEnrollmentId(submission.getEnrollmentId());
        feedback.setProgrammeGroupId(submission.getProgrammeGroupId());
        feedback.setSubjectType(submission.getSubjectType());
        feedback.setSubjectId(submission.getSubjectId());
        feedback.setPartnerInstitutionId(submission.getPartnerInstitutionId());
        feedback.setCountyId(submission.getCountyId());
        feedback.setRating(submission.getRating());
        feedback.setCategoryCode(submission.getCategoryCode());
        feedback.setAnswers(submission.getAnswers() == null || submission.getAnswers().isEmpty() ? null : Map.copyOf(submission.getAnswers()));
        feedback.setComment(trimToNull(submission.getComment()));
        feedback.setCallbackPhone(keepCallback ? trimToNull(submission.getCallbackPhone()) : null);
        feedback.setCallbackTime(keepCallback ? submission.getCallbackTime() : null);
        feedback.setLanguage(submission.getLanguage() == null ? DEFAULT_LANGUAGE : submission.getLanguage());
        feedback.setSubmittedAt(submission.getSubmittedAt());
        return feedback;
    }

    /** Two saves raced on a unique key: the same submission (a replay), or another one's reference. */
    private FeedbackReceiptDto resolveRace(final FeedbackSubmissionDto submission, final DataIntegrityViolationException race) {
        Optional<Feedback> winner = feedbackRepository.findBySourceRef(submission.getSourceRef());
        if (winner.isPresent()) {
            log.warn("[FEEDBACK][Submit] concurrent submission of the same flow; returning the saved one: feedbackId={}", winner.get().getId());
            return replayOf(winner.get());
        }
        if (feedbackRepository.existsByReference(submission.getReference())) {
            log.warn("[FEEDBACK][Submit] reference taken by a concurrent submission");
            throw ValidationException.duplicate("reference", "This reference is already used.");
        }
        throw race;
    }

    private void requireActiveInstitution(final Integer institutionId) {
        if (institutionId == null || !partnerInstitutionService.isActive(institutionId)) {
            throw ValidationException.field("partnerInstitutionId", "Choose an active facility.");
        }
    }

    /**
     * The receipt of a flow already saved under {@code sourceRef}, as a replay, so a channel's retry gets the same
     * answer before anything else about the request is checked (its caller token may have expired since).
     */
    @Transactional(readOnly = true)
    public Optional<FeedbackReceiptDto> findSaved(final String sourceRef) {
        return sourceRef == null ? Optional.empty() : feedbackRepository.findBySourceRef(sourceRef).map(FeedbackService::replayOf);
    }

    private static FeedbackReceiptDto replayOf(final Feedback feedback) {
        return new FeedbackReceiptDto(feedback.getId(), feedback.getReference(), true);
    }

    private static void requireText(final String value, final String field) {
        if (value == null || value.isBlank()) throw ValidationException.field(field, UserMessages.REQUIRED);
    }

    private static void requirePresent(final Object value, final String field) {
        if (value == null) throw ValidationException.field(field, UserMessages.REQUIRED);
    }

    private static void requireListed(final String value, final List<String> allowed, final String field) {
        if (value != null && !allowed.contains(value)) throw ValidationException.field(field, UserMessages.NOT_AN_ALLOWED_VALUE);
    }
}

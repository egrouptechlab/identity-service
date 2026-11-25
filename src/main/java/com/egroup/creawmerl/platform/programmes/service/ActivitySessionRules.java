package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.people.model.AssigneeRole;
import com.egroup.creawmerl.platform.people.model.PersonKind;
import com.egroup.creawmerl.platform.people.service.assignee.AssigneeService;
import com.egroup.creawmerl.platform.programmes.model.ActivitySession;
import com.egroup.creawmerl.platform.programmes.model.ActivityType;
import com.egroup.creawmerl.platform.programmes.model.ActivityTopic;
import com.egroup.creawmerl.platform.programmes.repository.ActivityTypeRepository;
import com.egroup.creawmerl.platform.programmes.repository.ActivityTopicRepository;
import com.egroup.creawmerl.shared.exception.ValidationException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ActivitySessionRules {
    private final ActivityTypeRepository types;
    private final ActivityTopicRepository topics;
    private final AssigneeService assignees;
    private final LiveEnrollmentService enrollments;

    public void requireEnrollment(final int pillarId, final Integer enrollmentId) {
        if (enrollmentId != null && enrollments.findLiveEnrollment(enrollmentId).filter(x -> x.pillarId() == pillarId).isEmpty()) {
            throw ValidationException.field("enrollment_id", "Choose an active enrolment in this pillar.");
        }
    }

    public void requireSelections(final ActivitySession session, final boolean typeChanged, final boolean topicChanged) {
        if (session.getActivityTypeId() != null && typeChanged) {
            types.findById(session.getActivityTypeId()).filter(ActivityType::isActive)
                    .filter(x -> x.getPillarId() == null || x.getPillarId().equals(session.getPillarId()))
                    .orElseThrow(() -> ValidationException.field("activity_type_id", "Choose an active type in this pillar."));
        }
        if (session.getActivityTopicId() != null && (typeChanged || topicChanged)) {
            topics.findById(session.getActivityTopicId())
                    .filter(x -> !topicChanged || x.isActive())
                    .filter(x -> Objects.equals(x.getActivityTypeId(), session.getActivityTypeId()))
                    .orElseThrow(() -> ValidationException.field("activity_topic_id", "Choose a topic belonging to this activity type."));
        }
    }

    public void requireFacilitator(final ActivitySession session) {
        var role = session.getTrainingModuleCode() == null ? AssigneeRole.FACILITATOR : AssigneeRole.TRAINER;
        if (session.getFacilitatorUserId() != null) {
            assignees.requireAssignable("facilitator_user_id", session.getPillarId(), role, PersonKind.STAFF, session.getFacilitatorUserId());
        } else if (session.getFacilitatorProfessionalId() != null) {
            assignees.requireAssignable("facilitator_professional_id", session.getPillarId(), role, PersonKind.PROFESSIONAL, session.getFacilitatorProfessionalId());
        }
    }
}

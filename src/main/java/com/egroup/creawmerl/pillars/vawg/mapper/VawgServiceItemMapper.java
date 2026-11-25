package com.egroup.creawmerl.pillars.vawg.mapper;

import com.egroup.creawmerl.pillars.vawg.dto.VawgServiceItemDto;
import com.egroup.creawmerl.pillars.vawg.dto.VawgServiceKind;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSession;
import com.egroup.creawmerl.pillars.vawg.model.CourtSession;
import com.egroup.creawmerl.pillars.vawg.model.LegalCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationSession;
import org.springframework.stereotype.Component;

/**
 * Shapes VAWG sessions and cases as the items a survivor can rate over the channels: kind, id, enrolment, date,
 * status and type code only. Notes, outcomes, agreement terms, case numbers and names are never copied.
 */
@Component
public class VawgServiceItemMapper {

    public VawgServiceItemDto toItem(final CounsellingSession session) {
        return new VawgServiceItemDto(VawgServiceKind.COUNSELLING_SESSION, session.getId(), session.getEnrollmentId(),
                session.getSessionDate(), session.getStatus(), nameOf(session.getSessionType()));
    }

    /** A mediation sitting, with its case's enrolment and case type. */
    public VawgServiceItemDto toItem(final MediationSession session, final MediationCase mediationCase) {
        return new VawgServiceItemDto(VawgServiceKind.MEDIATION_SESSION, session.getId(), mediationCase.getEnrollmentId(),
                session.getSessionDate(), session.getStatus(), nameOf(mediationCase.getCaseType()));
    }

    /** A legal case as a whole: dated when it opened, its court status as the status. */
    public VawgServiceItemDto toItem(final LegalCase legalCase) {
        return new VawgServiceItemDto(VawgServiceKind.LEGAL_CASE, legalCase.getId(), legalCase.getEnrollmentId(), legalCase.getOpenedDate(),
                nameOf(legalCase.getCourtStatus()), nameOf(legalCase.getCaseType()));
    }

    /** A court sitting, with its case's enrolment. */
    public VawgServiceItemDto toItem(final CourtSession session, final LegalCase legalCase) {
        return new VawgServiceItemDto(VawgServiceKind.COURT_SESSION, session.getId(), legalCase.getEnrollmentId(), session.getSessionDate(),
                session.getStatus(), nameOf(session.getSessionType()));
    }

    private static String nameOf(final Enum<?> value) {
        return value == null ? null : value.name();
    }
}

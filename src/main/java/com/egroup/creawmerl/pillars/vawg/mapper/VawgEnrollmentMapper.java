package com.egroup.creawmerl.pillars.vawg.mapper;

import com.egroup.creawmerl.platform.enrolment.dto.ProgressDto;
import com.egroup.creawmerl.pillars.vawg.dto.RecordNamesDto;
import com.egroup.creawmerl.pillars.vawg.model.CaseNumbers;
import com.egroup.creawmerl.pillars.vawg.model.CounsellingSession;
import com.egroup.creawmerl.pillars.vawg.model.LegalCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationCase;
import com.egroup.creawmerl.pillars.vawg.model.RiskAssessment;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Builds a VAWG enrolment's own parts: its progress figure and its fields on the portal's register. */
@Component
public class VawgEnrollmentMapper {

    /** The progress figure of counselling sessions held. */
    public static final String COUNSELLING_SESSIONS = "COUNSELLING_SESSIONS";
    /** Where CREAW works: a session's date starts there. */
    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");
    private static final Comparator<CounsellingSession> BY_DATE_AND_NUMBER =
            Comparator.comparing(CounsellingSession::getSessionDate).thenComparing(CounsellingSession::getSessionNo);

    /** Sessions held, open-ended; {@code lastAt} is the start of the latest session's day. */
    public ProgressDto toCounsellingProgress(final List<CounsellingSession> sessions) {
        Optional<CounsellingSession> latest = sessions.stream().max(BY_DATE_AND_NUMBER);
        return new ProgressDto(COUNSELLING_SESSIONS, sessions.size(), null,
                latest.map(session -> session.getSessionDate().atStartOfDay(NAIROBI).toInstant()).orElse(null));
    }

    /**
     * One enrolment's register fields from its live records: the counselling count and latest session (date, type,
     * counsellor), the newest legal case's number, and the mediation count and whether one is open.
     */
    public Map<String, Object> toRegisterFields(final List<CounsellingSession> sessions, final List<LegalCase> legalCases,
                                                final List<MediationCase> mediations, final RecordNamesDto names,
                                                final RiskAssessment latestRisk) {
        CounsellingSession latest = sessions.stream().max(BY_DATE_AND_NUMBER).orElse(null);
        Integer newestCaseId = legalCases.stream().map(LegalCase::getId).max(Comparator.naturalOrder()).orElse(null);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("counsellingCount", sessions.size());
        fields.put("counsellingLastDate", latest == null ? null : latest.getSessionDate());
        fields.put("counsellingLastType", latest == null ? null : latest.getSessionType());
        fields.put("counsellingLastCounsellor", latest == null ? null
                : names.personName(latest.getCounsellorUserId(), latest.getCounsellorProfessionalId(), latest.getCounsellorName()));
        fields.put("counsellingLastCounsellorKind", latest == null ? null
                : RecordNamesDto.personKind(latest.getCounsellorUserId(), latest.getCounsellorProfessionalId()));
        fields.put("legalCaseNumber", CaseNumbers.legalCase(newestCaseId));
        fields.put("hasLegalCase", newestCaseId != null);
        fields.put("mediationCount", mediations.size());
        fields.put("hasOpenMediation", mediations.stream().anyMatch(MediationCase::isOpen));
        fields.put("latestRiskLevel", latestRisk == null ? null : latestRisk.getRiskLevel());
        fields.put("latestRiskAssessedAt", latestRisk == null ? null : latestRisk.getAssessmentDate());
        return fields;
    }
}

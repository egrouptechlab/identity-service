package com.egroup.creawmerl.pillars.wee.mapper;

import com.egroup.creawmerl.pillars.wee.dto.BdsVisitAnswersDto;
import com.egroup.creawmerl.pillars.wee.dto.GraduationAnswersDto;
import com.egroup.creawmerl.pillars.wee.dto.GraduationResponseDto;
import com.egroup.creawmerl.pillars.wee.model.WeeBdsVisit;
import com.egroup.creawmerl.pillars.wee.model.WeeGraduation;
import com.egroup.creawmerl.pillars.wee.dto.WeeBdsVisitCaptureResultDto;
import com.egroup.creawmerl.pillars.wee.dto.WeeGraduationCaptureResultDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/** Translates BDS visits and graduations between the field forms, their rows and their API shapes. */
@Component
public class BdsMapper {

    public static final String VISIT_FORM = "WEE_BDS_VISIT";
    public static final String GRADUATION_FORM = "WEE_GRADUATION";

    /** A new visit from the form, before the server sets its number, award and follow-up date. */
    public WeeBdsVisit toNewVisit(final int enrollmentId, final String clientId, final BdsVisitAnswersDto answers) {
        WeeBdsVisit visit = new WeeBdsVisit();
        visit.setEnrollmentId(enrollmentId);
        visit.setClientId(clientId);
        visit.setVisitDate(answers.getVisitDate());
        visit.setSupportType(answers.getSupportType());
        visit.setMentorName(trimToNull(answers.getMentor()));
        visit.setBusinessStatus(answers.getBusinessStatus());
        visit.setRevenueTrend(answers.getRevenueTrend());
        visit.setRevenueLastMonth(answers.getRevenueLastMonth());
        visit.setPeopleEmployed(answers.getPeopleEmployed());
        visit.setGrantUtilisation(answers.getGrantUtilised());
        visit.setKeyChallenge(trimToNull(answers.getKeyChallenge()));
        visit.setNextFollowUp(answers.getNextFollowUp());
        visit.setRecommendGraduation(Boolean.TRUE.equals(answers.getRecommendForGraduation()));
        return visit;
    }

    /** Fills in the exit details the graduation form records. */
    public void applyGraduation(final WeeGraduation graduation, final String clientId, final GraduationAnswersDto answers) {
        graduation.setClientId(clientId);
        graduation.setGraduationDate(answers.getGraduationDate());
        graduation.setBusinessStatusAtExit(answers.getBusinessStatusAtExit());
        graduation.setMonthlyRevenueAtExit(answers.getMonthlyRevenueAtExit());
        graduation.setPeopleEmployed(answers.getPeopleEmployed());
        graduation.setSavingRegularly(answers.getSavingRegularly());
        graduation.setOfficerRemarks(trimToNull(answers.getOfficerRemarks()));
    }

    public WeeBdsVisitCaptureResultDto toVisitResult(final WeeBdsVisit visit, final boolean created) {
        Map<String, Object> answers = new LinkedHashMap<>();
        answers.put("visitNo", visit.getVisitNo());
        answers.put("visitDate", visit.getVisitDate());
        answers.put("supportType", visit.getSupportType());
        answers.put("mentor", visit.getMentorName());
        answers.put("businessStatus", visit.getBusinessStatus());
        answers.put("revenueTrend", visit.getRevenueTrend());
        answers.put("revenueLastMonth", visit.getRevenueLastMonth());
        answers.put("peopleEmployed", visit.getPeopleEmployed());
        answers.put("grantUtilised", visit.getGrantUtilisation());
        answers.put("keyChallenge", visit.getKeyChallenge());
        answers.put("nextFollowUp", visit.getNextFollowUp());
        answers.put("nextFollowUpDate", visit.getNextFollowUpDate());
        answers.put("recommendForGraduation", visit.isRecommendGraduation());
        return WeeBdsVisitCaptureResultDto.builder()
                .id(visit.getId())
                .table(WeeBdsVisit.TABLE)
                .formCode(VISIT_FORM)
                .clientId(visit.getClientId())
                .createdAt(visit.getCreatedAt())
                .answers(answers)
                .documents(List.of())
                .created(created)
                .build();
    }

    public WeeGraduationCaptureResultDto toGraduationResult(final WeeGraduation graduation, final List<DocumentResponseDto> documents, final boolean created) {
        Map<String, Object> answers = new LinkedHashMap<>();
        answers.put("graduationDate", graduation.getGraduationDate());
        answers.put("businessStatusAtExit", graduation.getBusinessStatusAtExit());
        answers.put("monthlyRevenueAtExit", graduation.getMonthlyRevenueAtExit());
        answers.put("peopleEmployed", graduation.getPeopleEmployed());
        answers.put("savingRegularly", graduation.getSavingRegularly());
        answers.put("officerRemarks", graduation.getOfficerRemarks());
        return WeeGraduationCaptureResultDto.builder()
                .id(graduation.getId())
                .table(WeeGraduation.TABLE)
                .formCode(GRADUATION_FORM)
                .clientId(graduation.getClientId())
                .createdAt(graduation.getCreatedAt())
                .answers(answers)
                .documents(documents)
                .created(created)
                .build();
    }

    /** The graduation with its participant and people's names. */
    public GraduationResponseDto toDto(final WeeGraduation graduation, final Integer participantId, final Map<Integer, String> participantNames,
                                       final Map<Integer, String> userNames) {
        return GraduationResponseDto.builder()
                .id(graduation.getId())
                .createdAt(graduation.getCreatedAt())
                .updatedAt(graduation.getUpdatedAt())
                .enrollmentId(graduation.getEnrollmentId())
                .participantId(participantId)
                .participantName(participantId == null ? null : participantNames.get(participantId))
                .graduationStatus(graduation.getGraduationStatus())
                .recommendedBy(graduation.getRecommendedBy())
                .recommendedByName(graduation.getRecommendedBy() == null ? null : userNames.get(graduation.getRecommendedBy()))
                .recommendedAt(graduation.getRecommendedAt())
                .recommendedInBdsVisitId(graduation.getRecommendedInBdsVisitId())
                .approvedBy(graduation.getApprovedBy())
                .approvedByName(graduation.getApprovedBy() == null ? null : userNames.get(graduation.getApprovedBy()))
                .approvedAt(graduation.getApprovedAt())
                .rejectionReason(graduation.getRejectionReason())
                .graduationDate(graduation.getGraduationDate())
                .businessStatusAtExit(graduation.getBusinessStatusAtExit())
                .monthlyRevenueAtExit(graduation.getMonthlyRevenueAtExit())
                .peopleEmployed(graduation.getPeopleEmployed())
                .savingRegularly(graduation.getSavingRegularly())
                .officerRemarks(graduation.getOfficerRemarks())
                .build();
    }
}

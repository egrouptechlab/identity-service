package com.egroup.creawmerl.pillars.vawg.mapper;

import com.egroup.creawmerl.pillars.vawg.dto.CounsellingSessionAnswersDto;
import com.egroup.creawmerl.pillars.vawg.dto.CounsellingSessionRequestDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateCounsellingSessionDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateLegalCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateMediationSessionDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateRiskAssessmentDto;
import com.egroup.creawmerl.pillars.vawg.dto.LegalCaseAnswersDto;
import com.egroup.creawmerl.pillars.vawg.dto.LegalCaseRequestDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationSessionAnswersDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationSessionFiltersDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationSessionRequestDto;
import com.egroup.creawmerl.pillars.vawg.dto.PersonPickDto;
import com.egroup.creawmerl.pillars.vawg.dto.RiskAssessmentAnswersDto;
import com.egroup.creawmerl.pillars.vawg.dto.RiskAssessmentRequestDto;
import com.egroup.creawmerl.pillars.vawg.dto.VawgRecordFiltersDto;
import com.egroup.creawmerl.pillars.vawg.model.PersonPickType;
import com.egroup.creawmerl.shared.dto.PagedFiltersDto;
import com.egroup.creawmerl.shared.exception.ValidationException;
import org.springframework.stereotype.Component;

/**
 * Turns the app's VAWG form answers into the create payloads the portal also uses, so both channels write
 * the same columns through the same services (mobile contract, VAWG records).
 */
@Component
public class VawgFieldRecordMapper {

    /** The assessor pick fills exactly one of the three assessor columns; the service checks it against the counsellors list. */
    public CreateRiskAssessmentDto toCreateRiskAssessment(final int enrollmentId, final RiskAssessmentRequestDto request) {
        RiskAssessmentAnswersDto answers = request.getAnswers();
        PersonPickDto assessedBy = answers.getAssessedBy();
        return CreateRiskAssessmentDto.builder()
                .enrollmentId(enrollmentId)
                .clientId(request.getClientId())
                .assessmentDate(answers.getAssessmentDate())
                .assessedByUserId(assessedBy.userId())
                .assessedByProfessionalId(assessedBy.professionalId())
                .assessedByName(assessedBy.typedName())
                .riskLevel(answers.getRiskLevel())
                .riskFactors(answers.getRiskFactors())
                .inImmediateDanger(answers.getInImmediateDanger())
                .safeToReturnHome(answers.getSafeToReturnHome())
                .safetyPlan(answers.getSafetyPlan())
                .build();
    }

    /** The counsellor pick fills exactly one of the three counsellor columns; {@code sessionNotes} is the {@code notes} column. */
    public CreateCounsellingSessionDto toCreateCounsellingSession(final int enrollmentId, final CounsellingSessionRequestDto request) {
        CounsellingSessionAnswersDto answers = request.getAnswers();
        PersonPickDto counsellor = answers.getCounsellor();
        return CreateCounsellingSessionDto.builder()
                .enrollmentId(enrollmentId)
                .clientId(request.getClientId())
                .sessionDate(answers.getSessionDate())
                .sessionType(answers.getSessionType())
                .counsellorUserId(counsellor.userId())
                .counsellorProfessionalId(counsellor.professionalId())
                .counsellorName(counsellor.typedName())
                .notes(answers.getSessionNotes())
                .build();
    }

    /**
     * The case row has only {@code advocate_professional_id}, so the advocate must be a partner professional
     * (422 on {@code answers.advocate} otherwise); the form's {@code notes} is the {@code outcome_notes} column.
     */
    public CreateLegalCaseDto toCreateLegalCase(final int enrollmentId, final LegalCaseRequestDto request) {
        LegalCaseAnswersDto answers = request.getAnswers();
        return CreateLegalCaseDto.builder()
                .enrollmentId(enrollmentId)
                .clientId(request.getClientId())
                .caseType(answers.getCaseType())
                .advocateProfessionalId(advocateProfessionalId(answers.getAdvocate()))
                .outcomeNotes(answers.getNotes())
                .build();
    }

    /**
     * The form's {@code outcome} is the agreement outcome and {@code followUpDate} the next sitting's date. The
     * mediation and the sitting's own outcome are left to the server; the mediator column holds a name only.
     */
    public CreateMediationSessionDto toCreateMediationSession(final MediationSessionRequestDto request) {
        MediationSessionAnswersDto answers = request.getAnswers();
        return CreateMediationSessionDto.builder()
                .clientId(request.getClientId())
                .sessionDate(answers.getSessionDate())
                .mediator(answers.getMediator().getName())
                .partiesPresent(answers.getPartiesPresent())
                .venue(answers.getVenue())
                .agreementOutcome(answers.getOutcome())
                .agreementTerms(answers.getAgreementTerms())
                .nextSessionDate(answers.getFollowUpDate())
                .build();
    }

    /** The portal list filters for one enrolment's records, with the app's paging. */
    public VawgRecordFiltersDto toRecordFilters(final int enrollmentId, final PagedFiltersDto paging) {
        return withPaging(new VawgRecordFiltersDto(), enrollmentId, paging);
    }

    /** The portal sitting-list filters for one enrolment's mediation sittings, with the app's paging. */
    public MediationSessionFiltersDto toMediationSessionFilters(final int enrollmentId, final PagedFiltersDto paging) {
        return withPaging(new MediationSessionFiltersDto(), enrollmentId, paging);
    }

    private static <T extends VawgRecordFiltersDto> T withPaging(final T filters, final int enrollmentId, final PagedFiltersDto paging) {
        filters.setEnrollmentId(enrollmentId);
        filters.setPage(paging.getPage());
        filters.setPageSize(paging.getPageSize());
        return filters;
    }

    private static Integer advocateProfessionalId(final PersonPickDto advocate) {
        if (advocate == null) return null;
        if (advocate.getType() != PersonPickType.PROFESSIONAL) {
            throw ValidationException.field("answers.advocate", "Choose an advocate from the partner professionals.");
        }
        return advocate.getId();
    }
}

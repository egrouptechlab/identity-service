package com.egroup.creawmerl.pillars.vawg.mapper;

import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateMediationCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationCaseResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationSessionResponseDto;
import com.egroup.creawmerl.pillars.vawg.dto.RecordNamesDto;
import com.egroup.creawmerl.pillars.vawg.model.CaseNumbers;
import com.egroup.creawmerl.pillars.vawg.model.CaseType;
import com.egroup.creawmerl.pillars.vawg.model.MediationCase;
import com.egroup.creawmerl.pillars.vawg.model.MediationSession;
import com.egroup.creawmerl.pillars.vawg.model.MediationStatus;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/** Builds mediation rows and converts them to the mediation both channels read, with its sittings' summary. */
@Component
public class MediationCaseMapper {

    /** The newest sitting first: by date, then by number. */
    private static final Comparator<MediationSession> LATEST_FIRST =
            Comparator.comparing(MediationSession::getSessionDate).thenComparing(MediationSession::getSessionNo).reversed();

    /** A portal mediation, open. */
    public MediationCase toNewCase(final CreateMediationCaseDto dto) {
        MediationCase mediationCase = toNewCase(dto.getEnrollmentId(), dto.getCaseType(), dto.getOpenedDate(), dto.getMediator());
        mediationCase.setRespondentName(trimToNull(dto.getRespondentName()));
        return mediationCase;
    }

    /** An open mediation; the app opens one with its first sitting. */
    public MediationCase toNewCase(final int enrollmentId, final CaseType caseType, final LocalDate openedDate, final String mediator) {
        MediationCase mediationCase = new MediationCase();
        mediationCase.setEnrollmentId(enrollmentId);
        mediationCase.setCaseType(caseType);
        mediationCase.setOpenedDate(openedDate);
        mediationCase.setMediator(trimToNull(mediator));
        return mediationCase;
    }

    /**
     * The mediation with its live {@code sessions} summarised; {@code includedSessions} and {@code documents}
     * are added when asked for, otherwise {@code null}.
     */
    public MediationCaseResponseDto toDto(final MediationCase mediationCase, final RecordNamesDto names, final List<MediationSession> sessions,
                                          final List<MediationSessionResponseDto> includedSessions, final List<DocumentResponseDto> documents) {
        MediationSession latest = sessions.stream().min(LATEST_FIRST).orElse(null);
        return MediationCaseResponseDto.builder()
                .id(mediationCase.getId())
                .createdAt(mediationCase.getCreatedAt())
                .updatedAt(mediationCase.getUpdatedAt())
                .status(mediationCase.getStatus())
                .caseNumber(CaseNumbers.mediationCase(mediationCase.getId()))
                .enrollmentId(mediationCase.getEnrollmentId())
                .participantId(names.participantOf(mediationCase.getEnrollmentId()))
                .participantName(names.participantNameOf(mediationCase.getEnrollmentId()))
                .caseType(mediationCase.getCaseType())
                .caseTypeRoute(mediationCase.getCaseType().getDefaultRoute())
                .openedDate(mediationCase.getOpenedDate())
                .mediator(mediationCase.getMediator())
                .respondentName(mediationCase.getRespondentName())
                .mediationStatus(MediationStatus.of(mediationCase))
                .outcome(mediationCase.getOutcome())
                .agreementTerms(mediationCase.getAgreementTerms())
                .closedDate(mediationCase.getClosedDate())
                .escalatedToLegalCaseId(mediationCase.getEscalatedToLegalCaseId())
                .escalatedCaseNumber(CaseNumbers.legalCase(mediationCase.getEscalatedToLegalCaseId()))
                .sessionCount(sessions.size())
                .lastSessionDate(latest == null ? null : latest.getSessionDate())
                .nextSessionDate(latest == null || !mediationCase.isOpen() ? null : latest.getNextSessionDate())
                .sessions(includedSessions)
                .documents(documents)
                .build();
    }
}

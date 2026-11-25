package com.egroup.creawmerl.pillars.vawg.service;

import com.egroup.creawmerl.platform.people.model.AssigneeRole;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateLegalCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.LegalCaseResponseDto;
import com.egroup.creawmerl.pillars.vawg.mapper.LegalCaseMapper;
import com.egroup.creawmerl.pillars.vawg.model.LegalCase;
import com.egroup.creawmerl.pillars.vawg.repository.LegalCaseRepository;
import com.egroup.creawmerl.pillars.vawg.service.AssigneeChecks;
import com.egroup.creawmerl.pillars.vawg.service.VawgAccess;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

/**
 * Corrects an open legal case's details. The court and mediation summary is the server's and isn't in the
 * body (so writing it → 422); a closed case can't change. HTTP method gates require global {@code UPDATE}
 * for corrections.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LegalCaseUpdateService {

    private final LegalCaseRepository caseRepository;
    private final LegalQueryService queryService;
    private final VawgAccess access;
    private final AssigneeChecks assigneeChecks;
    private final LegalCaseMapper caseMapper;

    @Auditable(payloadIndex = 1)
    @Transactional
    public LegalCaseResponseDto correctCase(final int caseId, final UpdateLegalCaseDto dto) {
        int pillarId = access.requireActivePillar();
        LegalCase legalCase = queryService.findCase(caseId);
        LegalCaseClosureService.requireOpen(legalCase);
        if (!Objects.equals(dto.getAdvocateProfessionalId(), legalCase.getAdvocateProfessionalId())) {
            assigneeChecks.requireAssignable("advocateProfessionalId", AssigneeRole.ADVOCATE, pillarId, null, dto.getAdvocateProfessionalId());
        }
        caseMapper.applyCorrection(legalCase, dto);
        caseRepository.save(legalCase);
        log.info("[VAWG][LegalCase] case corrected: legalCaseId={}", caseId);
        return queryService.toCaseDto(legalCase);
    }
}

package com.egroup.creawmerl.platform.people.service.professional;

import com.egroup.creawmerl.platform.people.dto.CreatePartnerProfessionalDto;
import com.egroup.creawmerl.platform.people.dto.PartnerProfessionalResponseDto;
import com.egroup.creawmerl.platform.people.dto.UpdatePartnerProfessionalDto;
import com.egroup.creawmerl.platform.people.model.PartnerProfessional;
import com.egroup.creawmerl.platform.people.model.PartnerInstitution;
import com.egroup.creawmerl.platform.people.repository.PartnerProfessionalRepository;
import com.egroup.creawmerl.platform.people.repository.PartnerInstitutionRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/**
 * Creating and editing professionals under {@code /admin/professionals} (portal contract, Partner
 * professionals). The contact formats and the refusal of masked values are checked on the request
 * body; the affiliated institution must be an active partner institution.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PartnerProfessionalUpdateService {

    private final PartnerProfessionalRepository professionalRepository;
    private final PartnerInstitutionRepository institutionRepository;
    private final PartnerProfessionalQueryService professionalQueryService;

    /** Creates a professional; 422 for an inactive institution. */
    @Auditable
    @Transactional
    public PartnerProfessionalResponseDto createProfessional(final CreatePartnerProfessionalDto dto) {
        PartnerProfessional professional = new PartnerProfessional();
        professional.setFirstName(dto.getFirstName().trim());
        professional.setMiddleName(trimToNull(dto.getMiddleName()));
        professional.setLastName(dto.getLastName().trim());
        professional.setProfessionType(dto.getProfessionType());
        professional.setServiceDescription(trimToNull(dto.getServiceDescription()));
        professional.setAffiliatedInstitutionId(requireActiveInstitution(dto.getAffiliatedInstitutionId()));
        professional.setPhoneNumber(trimToNull(dto.getPhoneNumber()));
        professional.setEmail(trimToNull(dto.getEmail()));
        professional.setNotes(trimToNull(dto.getNotes()));
        if (dto.getStatus() != null) professional.setStatus(dto.getStatus().name());
        professionalRepository.saveAndFlush(professional);
        log.info("[PROFESSIONAL][Create] partner professional created: professionalId={}, affiliatedInstitutionId={}, professionType={}", professional.getId(), professional.getAffiliatedInstitutionId(), professional.getProfessionType());
        return professionalQueryService.toDto(professional);
    }

    /** Applies the fields sent; 404 when the professional is missing or deleted. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public PartnerProfessionalResponseDto updateProfessional(final int professionalId, final UpdatePartnerProfessionalDto dto) {
        PartnerProfessional professional = professionalRepository.findById(professionalId).filter(found -> !found.isDeleted())
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));

        if (dto.getFirstName() != null) professional.setFirstName(dto.getFirstName().trim());
        if (dto.getMiddleName() != null) professional.setMiddleName(trimToNull(dto.getMiddleName()));
        if (dto.getLastName() != null) professional.setLastName(dto.getLastName().trim());
        if (dto.getProfessionType() != null) professional.setProfessionType(dto.getProfessionType());
        if (dto.getServiceDescription() != null) professional.setServiceDescription(trimToNull(dto.getServiceDescription()));
        if (dto.getAffiliatedInstitutionId() != null && !dto.getAffiliatedInstitutionId().equals(professional.getAffiliatedInstitutionId())) {
            professional.setAffiliatedInstitutionId(requireActiveInstitution(dto.getAffiliatedInstitutionId()));
        }
        if (dto.getPhoneNumber() != null) professional.setPhoneNumber(trimToNull(dto.getPhoneNumber()));
        if (dto.getEmail() != null) professional.setEmail(trimToNull(dto.getEmail()));
        if (dto.getNotes() != null) professional.setNotes(trimToNull(dto.getNotes()));
        if (dto.getStatus() != null) professional.setStatus(dto.getStatus().name());
        professionalRepository.saveAndFlush(professional);
        log.info("[PROFESSIONAL][Update] partner professional updated: professionalId={}, status={}", professionalId, professional.getStatus());
        return professionalQueryService.toDto(professional);
    }

    /** {@code institutionId} when it names an active partner institution (or is {@code null}); otherwise 422. */
    private Integer requireActiveInstitution(final Integer institutionId) {
        if (institutionId != null && institutionRepository.findById(institutionId).filter(PartnerInstitution::isActive).isEmpty()) {
            throw ValidationException.field("affiliated_institution_id", "Choose an active partner institution.");
        }
        return institutionId;
    }
}

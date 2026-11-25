package com.egroup.creawmerl.platform.documents.service;

import com.egroup.creawmerl.platform.documents.dto.DocumentRequirementResponseDto;
import com.egroup.creawmerl.platform.documents.mapper.DocumentRequirementMapper;
import com.egroup.creawmerl.platform.documents.repository.DocumentRequirementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Read access to {@code document_requirement} for other modules. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentRequirementService {

    private final DocumentRequirementRepository requirementRepository;
    private final DocumentRequirementMapper requirementMapper;

    /** Active requirements, in their sort order. */
    public List<DocumentRequirementResponseDto> listRequirements() {
        return requirementMapper.toDtoList(requirementRepository.findActive());
    }
}

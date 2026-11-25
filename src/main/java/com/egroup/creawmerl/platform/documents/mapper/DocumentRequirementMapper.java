package com.egroup.creawmerl.platform.documents.mapper;

import com.egroup.creawmerl.platform.documents.dto.DocumentRequirementResponseDto;
import com.egroup.creawmerl.platform.documents.model.DocumentRequirement;
import org.springframework.stereotype.Component;

import java.util.List;

/** Converts {@code document_requirement} rows to DTOs. */
@Component
public class DocumentRequirementMapper {

    public DocumentRequirementResponseDto toDto(final DocumentRequirement requirement) {
        return DocumentRequirementResponseDto.builder()
                .pillarId(requirement.getPillarId())
                .formCode(requirement.getFormCode())
                .documentType(requirement.getDocumentType())
                .required(requirement.isRequired())
                .canDefer(requirement.isCanDefer())
                .order(requirement.getSortOrder())
                .description(requirement.getDescription())
                .build();
    }

    public List<DocumentRequirementResponseDto> toDtoList(final List<DocumentRequirement> requirements) {
        return requirements.stream().map(this::toDto).toList();
    }
}

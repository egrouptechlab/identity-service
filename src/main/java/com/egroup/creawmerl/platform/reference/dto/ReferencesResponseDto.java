package com.egroup.creawmerl.platform.reference.dto;

import com.egroup.creawmerl.platform.documents.dto.DocumentRequirementResponseDto;
import com.egroup.creawmerl.platform.location.dto.CountyNodeResponseDto;
import com.egroup.creawmerl.shared.dto.ReferenceListItemResponseDto;

import java.util.List;
import java.util.Map;

/**
 * All the reference data in one payload: every option list, the pillars with their stages, the
 * location tree and the document requirements. {@code version} changes whenever any of the rest
 * does, so a client can tell when its cached copy is stale ({@code GET /references}).
 */
public record ReferencesResponseDto(String version, List<ReferencePillarResponseDto> pillars, List<CountyNodeResponseDto> locations,
        Map<String, List<ReferenceListItemResponseDto>> lists, List<DocumentRequirementResponseDto> documentRequirements) {
}

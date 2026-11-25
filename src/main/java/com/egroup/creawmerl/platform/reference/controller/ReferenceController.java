package com.egroup.creawmerl.platform.reference.controller;

import com.egroup.creawmerl.platform.reference.service.ReferenceService;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Serves the reference data every screen needs: option lists, pillars and their stages, the
 * location tree and document requirements, in one call.
 *
 * <p>Served at {@code GET /references}, shared by the portal and the field app (mobile contract, Reference data).
 */
@RestController
@RequestMapping("/references")
@RequiredArgsConstructor
public class ReferenceController {

    private final ReferenceService referenceService;

    @GetMapping
    public ResponseEntity<ResponseDto> getReferences() {
        return ResponseUtils.ok(referenceService.getReferences());
    }
}

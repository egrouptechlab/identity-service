package com.egroup.creawmerl.platform.pillar.controller;

import com.egroup.creawmerl.platform.pillar.dto.CreatePillarDto;
import com.egroup.creawmerl.platform.pillar.dto.UpdatePillarDto;
import com.egroup.creawmerl.platform.pillar.service.PillarAdminService;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Pillar management under {@code /pillars} (portal contract, Lookups). */
@RestController
@RequestMapping("/pillars")
@RequiredArgsConstructor
public class PillarController {

    private final PillarAdminService pillarAdminService;

    @GetMapping
    public ResponseEntity<ResponseDto> listPillars(@Valid @ModelAttribute final LookupFiltersDto filters) {
        return ResponseUtils.ok(pillarAdminService.listPillars(filters));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> createPillar(@Valid @RequestBody final CreatePillarDto body) {
        return ResponseUtils.created(pillarAdminService.createPillar(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> updatePillar(@PathVariable @Positive final int id, @Valid @RequestBody final UpdatePillarDto body) {
        return ResponseUtils.ok(pillarAdminService.updatePillar(id, body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ResponseDto> deletePillar(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(pillarAdminService.deletePillar(id));
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<ResponseDto> restorePillar(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(pillarAdminService.restorePillar(id));
    }
}

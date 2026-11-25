package com.egroup.creawmerl.platform.people.controller;

import com.egroup.creawmerl.platform.people.dto.CreatePartnerInstitutionDto;
import com.egroup.creawmerl.platform.people.dto.UpdatePartnerInstitutionDto;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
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

/** Partner institutions under {@code /partner-institutions} (portal contract, Lookups). */
@RestController
@RequestMapping("/partner-institutions")
@RequiredArgsConstructor
public class PartnerInstitutionController {

    private final PartnerInstitutionService partnerInstitutionService;

    @GetMapping
    public ResponseEntity<ResponseDto> listPartnerInstitutions(@Valid @ModelAttribute final LookupFiltersDto filters) {
        return ResponseUtils.ok(partnerInstitutionService.listPartnerInstitutions(filters));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> createPartnerInstitution(@Valid @RequestBody final CreatePartnerInstitutionDto body) {
        return ResponseUtils.created(partnerInstitutionService.createPartnerInstitution(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> updatePartnerInstitution(@PathVariable @Positive final int id, @Valid @RequestBody final UpdatePartnerInstitutionDto body) {
        return ResponseUtils.ok(partnerInstitutionService.updatePartnerInstitution(id, body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ResponseDto> deletePartnerInstitution(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(partnerInstitutionService.deletePartnerInstitution(id));
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<ResponseDto> restorePartnerInstitution(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(partnerInstitutionService.restorePartnerInstitution(id));
    }
}

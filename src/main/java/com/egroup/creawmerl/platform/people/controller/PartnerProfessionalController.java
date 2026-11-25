package com.egroup.creawmerl.platform.people.controller;

import com.egroup.creawmerl.platform.people.dto.CreatePartnerProfessionalDto;
import com.egroup.creawmerl.platform.people.dto.PartnerProfessionalFiltersDto;
import com.egroup.creawmerl.platform.people.dto.UpdatePartnerProfessionalDto;
import com.egroup.creawmerl.platform.people.service.professional.PartnerProfessionalUpdateService;
import com.egroup.creawmerl.platform.people.service.professional.PartnerProfessionalQueryService;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Manages the directory of partner professionals: the counsellors, advocates, trainers and others
 * outside CREAW who serve participants. Routes are checked by the route permissions.
 *
 * <p>Served at {@code /admin/professionals} (portal contract, Partner professionals).
 */
@RestController
@RequestMapping("/admin/professionals")
@RequiredArgsConstructor
public class PartnerProfessionalController {

    private final PartnerProfessionalQueryService professionalQueryService;
    private final PartnerProfessionalUpdateService professionalUpdateService;

    @GetMapping
    public ResponseEntity<ResponseDto> listProfessionals(@Valid @ModelAttribute final PartnerProfessionalFiltersDto filters) {
        return ResponseUtils.ok(professionalQueryService.listProfessionals(filters));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getProfessional(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(professionalQueryService.getProfessional(id));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> createProfessional(@Valid @RequestBody final CreatePartnerProfessionalDto body) {
        return ResponseUtils.created(professionalUpdateService.createProfessional(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> updateProfessional(@PathVariable @Positive final int id, @Valid @RequestBody final UpdatePartnerProfessionalDto body) {
        return ResponseUtils.ok(professionalUpdateService.updateProfessional(id, body));
    }
}

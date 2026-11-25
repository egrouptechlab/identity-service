package com.egroup.creawmerl.platform.participants.controller;

import com.egroup.creawmerl.platform.participants.dto.CreateOrganisationDto;
import com.egroup.creawmerl.platform.participants.dto.OrganisationFiltersDto;
import com.egroup.creawmerl.platform.participants.dto.UpdateOrganisationDto;
import com.egroup.creawmerl.platform.participants.service.organisation.OrganisationUpdateService;
import com.egroup.creawmerl.platform.participants.service.organisation.OrganisationQueryService;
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
 * The register of women's rights organisations: list, read, register and edit them, under the route
 * permissions.
 *
 * <p>Served at {@code /organisations} (portal contract, Organisations).
 */
@RestController
@RequestMapping("/organisations")
@RequiredArgsConstructor
public class OrganisationController {

    private final OrganisationQueryService queryService;
    private final OrganisationUpdateService updateService;

    @GetMapping
    public ResponseEntity<ResponseDto> listOrganisations(@Valid @ModelAttribute final OrganisationFiltersDto filters) {
        return ResponseUtils.ok(queryService.listOrganisations(filters));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getOrganisation(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(queryService.getOrganisation(id));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> createOrganisation(@Valid @RequestBody final CreateOrganisationDto body) {
        return ResponseUtils.created(updateService.createOrganisation(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> updateOrganisation(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateOrganisationDto body) {
        return ResponseUtils.ok(updateService.updateOrganisation(id, body));
    }
}

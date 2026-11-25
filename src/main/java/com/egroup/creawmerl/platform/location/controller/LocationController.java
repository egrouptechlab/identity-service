package com.egroup.creawmerl.platform.location.controller;

import com.egroup.creawmerl.platform.location.dto.CreateCountyDto;
import com.egroup.creawmerl.platform.location.dto.CreateSubCountyDto;
import com.egroup.creawmerl.platform.location.dto.CreateWardDto;
import com.egroup.creawmerl.platform.location.dto.UpdateCountyDto;
import com.egroup.creawmerl.platform.location.dto.UpdateSubCountyDto;
import com.egroup.creawmerl.platform.location.dto.UpdateWardDto;
import com.egroup.creawmerl.platform.location.service.CountyAdminService;
import com.egroup.creawmerl.platform.location.service.SubCountyAdminService;
import com.egroup.creawmerl.platform.location.service.WardAdminService;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * Managing counties, sub-counties and wards, each its own resource (portal contract, Lookups). Access and rules
 * live in the three admin services.
 */
@RestController
@RequiredArgsConstructor
public class LocationController {

    private final CountyAdminService countyAdminService;
    private final SubCountyAdminService subCountyAdminService;
    private final WardAdminService wardAdminService;

    @GetMapping("/counties")
    public ResponseEntity<ResponseDto> listCounties(@Valid @ModelAttribute final LookupFiltersDto filters) {
        return ResponseUtils.ok(countyAdminService.listCounties(filters));
    }

    @PostMapping("/counties")
    public ResponseEntity<ResponseDto> createCounty(@Valid @RequestBody final CreateCountyDto body) {
        return ResponseUtils.created(countyAdminService.createCounty(body));
    }

    @PatchMapping("/counties/{id}")
    public ResponseEntity<ResponseDto> updateCounty(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateCountyDto body) {
        return ResponseUtils.ok(countyAdminService.updateCounty(id, body));
    }

    @DeleteMapping("/counties/{id}")
    public ResponseEntity<ResponseDto> deleteCounty(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(countyAdminService.deleteCounty(id));
    }

    @PostMapping("/counties/{id}/restore")
    public ResponseEntity<ResponseDto> restoreCounty(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(countyAdminService.restoreCounty(id));
    }

    @GetMapping("/sub-counties")
    public ResponseEntity<ResponseDto> listSubCounties(@Valid @ModelAttribute final LookupFiltersDto filters) {
        return ResponseUtils.ok(subCountyAdminService.listSubCounties(filters));
    }

    @PostMapping("/sub-counties")
    public ResponseEntity<ResponseDto> createSubCounty(@Valid @RequestBody final CreateSubCountyDto body) {
        return ResponseUtils.created(subCountyAdminService.createSubCounty(body));
    }

    @PatchMapping("/sub-counties/{id}")
    public ResponseEntity<ResponseDto> updateSubCounty(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateSubCountyDto body) {
        return ResponseUtils.ok(subCountyAdminService.updateSubCounty(id, body));
    }

    @DeleteMapping("/sub-counties/{id}")
    public ResponseEntity<ResponseDto> deleteSubCounty(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(subCountyAdminService.deleteSubCounty(id));
    }

    @PostMapping("/sub-counties/{id}/restore")
    public ResponseEntity<ResponseDto> restoreSubCounty(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(subCountyAdminService.restoreSubCounty(id));
    }

    @GetMapping("/wards")
    public ResponseEntity<ResponseDto> listWards(@Valid @ModelAttribute final LookupFiltersDto filters) {
        return ResponseUtils.ok(wardAdminService.listWards(filters));
    }

    @PostMapping("/wards")
    public ResponseEntity<ResponseDto> createWard(@Valid @RequestBody final CreateWardDto body) {
        return ResponseUtils.created(wardAdminService.createWard(body));
    }

    @PatchMapping("/wards/{id}")
    public ResponseEntity<ResponseDto> updateWard(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateWardDto body) {
        return ResponseUtils.ok(wardAdminService.updateWard(id, body));
    }

    @DeleteMapping("/wards/{id}")
    public ResponseEntity<ResponseDto> deleteWard(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(wardAdminService.deleteWard(id));
    }

    @PostMapping("/wards/{id}/restore")
    public ResponseEntity<ResponseDto> restoreWard(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(wardAdminService.restoreWard(id));
    }
}

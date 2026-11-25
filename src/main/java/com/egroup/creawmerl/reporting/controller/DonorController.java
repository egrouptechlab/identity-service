package com.egroup.creawmerl.reporting.controller;

import com.egroup.creawmerl.platform.projects.dto.CreateDonorDto;
import com.egroup.creawmerl.platform.projects.dto.UpdateDonorDto;
import com.egroup.creawmerl.reporting.service.donor.DonorUpdateService;
import com.egroup.creawmerl.reporting.service.donor.DonorQueryService;
import com.egroup.creawmerl.shared.dto.FieldErrorDto;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.Set;

@RestController
@RequestMapping("/donors")
@RequiredArgsConstructor
public class DonorController {

    private static final Set<String> DONOR_INCLUDES = Set.of("projects");

    private final DonorQueryService donorQueryService;
    private final DonorUpdateService donorUpdateService;

    @GetMapping
    public ResponseEntity<ResponseDto> listDonors(@Valid @ModelAttribute final LookupFiltersDto filters) {
        return ResponseUtils.ok(donorQueryService.listDonors(filters));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getDonor(@PathVariable @Positive final Integer id,
                                                @RequestParam(required = false) final String include) {
        return ResponseUtils.ok(donorQueryService.getDonor(id, parseIncludes(include).contains("projects")));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> createDonor(@Valid @RequestBody final CreateDonorDto body) {
        return ResponseUtils.created(donorUpdateService.createDonor(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> updateDonor(@PathVariable @Positive final Integer id,
                                                   @Valid @RequestBody final UpdateDonorDto body) {
        return ResponseUtils.ok(donorUpdateService.updateDonor(id, body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ResponseDto> deleteDonor(@PathVariable @Positive final Integer id) {
        return ResponseUtils.ok(donorUpdateService.deleteDonor(id));
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<ResponseDto> restoreDonor(@PathVariable @Positive final Integer id) {
        return ResponseUtils.ok(donorUpdateService.restoreDonor(id));
    }

    private static Set<String> parseIncludes(final String include) {
        if (include == null) return Set.of();
        Set<String> includes = Arrays.stream(include.split(",", -1)).map(String::trim)
                .collect(java.util.stream.Collectors.toSet());
        if (!DONOR_INCLUDES.containsAll(includes)) {
            throw new ValidationException(UserMessages.INVALID_INPUT,
                    java.util.List.of(new FieldErrorDto("include", FieldErrorDto.INVALID, UserMessages.UNKNOWN_INCLUDE)));
        }
        return includes;
    }
}

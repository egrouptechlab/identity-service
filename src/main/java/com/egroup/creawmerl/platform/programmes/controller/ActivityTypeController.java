package com.egroup.creawmerl.platform.programmes.controller;

import com.egroup.creawmerl.platform.programmes.dto.CreateActivityTypeDto;
import com.egroup.creawmerl.platform.programmes.dto.UpdateActivityTypeDto;
import com.egroup.creawmerl.platform.programmes.service.ActivityTypeService;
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

/** Activity types under {@code /activity-types} (portal contract, Lookups). */
@RestController
@RequestMapping("/activity-types")
@RequiredArgsConstructor
public class ActivityTypeController {

    private final ActivityTypeService activityTypeService;

    @GetMapping
    public ResponseEntity<ResponseDto> listActivityTypes(@Valid @ModelAttribute final LookupFiltersDto filters) {
        return ResponseUtils.ok(activityTypeService.listActivityTypes(filters));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> createActivityType(@Valid @RequestBody final CreateActivityTypeDto body) {
        return ResponseUtils.created(activityTypeService.createActivityType(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> updateActivityType(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateActivityTypeDto body) {
        return ResponseUtils.ok(activityTypeService.updateActivityType(id, body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ResponseDto> deleteActivityType(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(activityTypeService.deleteActivityType(id));
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<ResponseDto> restoreActivityType(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(activityTypeService.restoreActivityType(id));
    }
}

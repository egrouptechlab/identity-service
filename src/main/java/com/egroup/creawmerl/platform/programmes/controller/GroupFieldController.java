package com.egroup.creawmerl.platform.programmes.controller;

import com.egroup.creawmerl.platform.programmes.dto.*;
import com.egroup.creawmerl.platform.programmes.service.*;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class GroupFieldController {
    private final GroupQueryService queries;
    private final GroupIntakeService intake;

    @GetMapping("/field/pillars/{pillar}/groups")
    public ResponseEntity<ResponseDto> list(@PathVariable final String pillar, @Valid @ModelAttribute final GroupFiltersDto filters) {
        return ResponseUtils.ok(queries.listGroups(pillar, filters));
    }

    @PostMapping("/field/pillars/{pillar}/groups")
    public ResponseEntity<ResponseDto> submit(@PathVariable final String pillar, @Valid @RequestBody final CreateProgrammeGroupDto dto) {
        var result = intake.submitGroup(pillar, dto);
        return result.isCreated() ? ResponseUtils.created(result.getGroup()) : ResponseUtils.ok(result.getGroup());
    }

    @GetMapping("/field/groups/{id}")
    public ResponseEntity<ResponseDto> get(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(queries.getGroup(id));
    }
}

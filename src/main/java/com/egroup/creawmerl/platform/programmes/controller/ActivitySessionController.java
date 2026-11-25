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
@RequestMapping("/pillars/{pillar}/activity-sessions")
@RequiredArgsConstructor
public class ActivitySessionController {
    private final ActivitySessionQueryService queries;
    private final ActivitySessionIntakeService intake;
    private final ActivitySessionUpdateService updates;

    @GetMapping
    public ResponseEntity<ResponseDto> list(@PathVariable final String pillar, @Valid @ModelAttribute final SessionFiltersDto filters) {
        return ResponseUtils.ok(queries.listSessions(pillar, filters));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> get(@PathVariable final String pillar, @PathVariable @Positive final int id) {
        return ResponseUtils.ok(queries.getSession(pillar, id));
    }
    @PostMapping
    public ResponseEntity<ResponseDto> create(@PathVariable final String pillar, @Valid @RequestBody final CreateActivitySessionDto dto) {
        return ResponseUtils.created(intake.createSession(pillar, dto));
    }
    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> update(@PathVariable final String pillar, @PathVariable @Positive final int id,
                                             @Valid @RequestBody final UpdateActivitySessionDto dto) {
        return ResponseUtils.ok(updates.updateSession(pillar, id, dto));
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<ResponseDto> delete(@PathVariable final String pillar, @PathVariable @Positive final int id) {
        return ResponseUtils.ok(updates.deleteSession(pillar, id));
    }
    @PostMapping("/{id}/restore")
    public ResponseEntity<ResponseDto> restore(@PathVariable final String pillar, @PathVariable @Positive final int id) {
        return ResponseUtils.ok(updates.restoreSession(pillar, id));
    }
}

package com.egroup.creawmerl.pillars.vawg.controller;

import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import com.egroup.creawmerl.pillars.vawg.dto.CreateMediationSessionDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationSessionFiltersDto;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateMediationSessionDto;
import com.egroup.creawmerl.pillars.vawg.service.MediationQueryService;
import com.egroup.creawmerl.pillars.vawg.service.MediationSessionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The portal's VAWG mediation sittings: list, read, log, correct and remove.
 *
 * <p>Served at {@code /pillars/vawg/mediation-sessions}, replacing {@code ?table=mediation_session}.
 */
@RestController
@RequestMapping("/pillars/vawg/mediation-sessions")
@RequiredArgsConstructor
public class MediationSessionController {

    private final MediationQueryService queryService;
    private final MediationSessionService sessionService;

    @GetMapping
    public ResponseEntity<ResponseDto> listSessions(@Valid @ModelAttribute final MediationSessionFiltersDto filters) {
        return ResponseUtils.ok(queryService.listSessions(filters));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getSession(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(queryService.getSession(id));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> logSession(@Valid @RequestBody final CreateMediationSessionDto body) {
        return ResponseUtils.created(sessionService.logSession(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> correctSession(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateMediationSessionDto body) {
        return ResponseUtils.ok(sessionService.correctSession(id, body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ResponseDto> removeSession(@PathVariable @Positive final int id) {
        sessionService.removeSession(id);
        return ResponseUtils.ok(null);
    }
}

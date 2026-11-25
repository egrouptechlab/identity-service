package com.egroup.creawmerl.pillars.vawg.controller;

import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import com.egroup.creawmerl.pillars.vawg.dto.CourtSessionFiltersDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateCourtSessionDto;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateCourtSessionDto;
import com.egroup.creawmerl.pillars.vawg.service.CourtSessionService;
import com.egroup.creawmerl.pillars.vawg.service.LegalQueryService;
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
 * The portal's VAWG court sittings: list, read, log, correct and remove.
 *
 * <p>Served at {@code /pillars/vawg/court-sessions}, replacing {@code ?table=court_session}.
 */
@RestController
@RequestMapping("/pillars/vawg/court-sessions")
@RequiredArgsConstructor
public class CourtSessionController {

    private final LegalQueryService queryService;
    private final CourtSessionService sessionService;

    @GetMapping
    public ResponseEntity<ResponseDto> listSessions(@Valid @ModelAttribute final CourtSessionFiltersDto filters) {
        return ResponseUtils.ok(queryService.listSessions(filters));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getSession(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(queryService.getSession(id));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> logSession(@Valid @RequestBody final CreateCourtSessionDto body) {
        return ResponseUtils.created(sessionService.logSession(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> correctSession(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateCourtSessionDto body) {
        return ResponseUtils.ok(sessionService.correctSession(id, body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ResponseDto> removeSession(@PathVariable @Positive final int id) {
        sessionService.removeSession(id);
        return ResponseUtils.ok(null);
    }
}

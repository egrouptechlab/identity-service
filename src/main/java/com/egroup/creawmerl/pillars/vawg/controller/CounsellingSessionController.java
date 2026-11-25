package com.egroup.creawmerl.pillars.vawg.controller;

import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import com.egroup.creawmerl.pillars.vawg.dto.CreateCounsellingSessionDto;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateCounsellingSessionDto;
import com.egroup.creawmerl.pillars.vawg.dto.VawgRecordFiltersDto;
import com.egroup.creawmerl.pillars.vawg.service.CounsellingSessionQueryService;
import com.egroup.creawmerl.pillars.vawg.service.CounsellingSessionService;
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
 * The portal's VAWG counselling sessions: list, read, log and correct.
 *
 * <p>Served at {@code /pillars/vawg/counselling-sessions}, replacing {@code ?table=counselling_session}.
 */
@RestController
@RequestMapping("/pillars/vawg/counselling-sessions")
@RequiredArgsConstructor
public class CounsellingSessionController {

    private final CounsellingSessionQueryService queryService;
    private final CounsellingSessionService sessionService;

    @GetMapping
    public ResponseEntity<ResponseDto> listSessions(@Valid @ModelAttribute final VawgRecordFiltersDto filters) {
        return ResponseUtils.ok(queryService.listSessions(filters));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getSession(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(queryService.getSession(id));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> logSession(@Valid @RequestBody final CreateCounsellingSessionDto body) {
        return ResponseUtils.created(sessionService.logSession(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> correctSession(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateCounsellingSessionDto body) {
        return ResponseUtils.ok(sessionService.correctSession(id, body));
    }
}

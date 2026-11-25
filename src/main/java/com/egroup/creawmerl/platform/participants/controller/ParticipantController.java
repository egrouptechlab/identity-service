package com.egroup.creawmerl.platform.participants.controller;

import com.egroup.creawmerl.platform.participants.dto.CreateParticipantDto;
import com.egroup.creawmerl.platform.participants.dto.ParticipantFiltersDto;
import com.egroup.creawmerl.platform.participants.dto.UpdateParticipantDto;
import com.egroup.creawmerl.platform.participants.service.participant.ParticipantQueryService;
import com.egroup.creawmerl.platform.participants.service.participant.ParticipantRegistrationService;
import com.egroup.creawmerl.platform.participants.service.participant.ParticipantUpdateService;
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
 * The portal's participant registry: list, read, register and correct participants.
 *
 * <p>Served at {@code /participants} (portal contract, Participants).
 */
@RestController
@RequestMapping("/participants")
@RequiredArgsConstructor
public class ParticipantController {

    private final ParticipantQueryService queryService;
    private final ParticipantRegistrationService registrationService;
    private final ParticipantUpdateService updateService;

    @GetMapping
    public ResponseEntity<ResponseDto> listParticipants(@Valid @ModelAttribute final ParticipantFiltersDto filters) {
        return ResponseUtils.ok(queryService.listParticipants(filters));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getParticipant(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(queryService.getParticipant(id));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> registerParticipant(@Valid @RequestBody final CreateParticipantDto body) {
        return ResponseUtils.created(registrationService.registerParticipant(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> updateParticipant(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateParticipantDto body) {
        return ResponseUtils.ok(updateService.updateParticipant(id, body));
    }
}

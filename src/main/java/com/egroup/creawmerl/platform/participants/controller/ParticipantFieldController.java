package com.egroup.creawmerl.platform.participants.controller;

import com.egroup.creawmerl.platform.participants.dto.FieldParticipantFiltersDto;
import com.egroup.creawmerl.platform.participants.dto.FieldRegistrationDto;
import com.egroup.creawmerl.platform.participants.dto.RegisterParticipantDto;
import com.egroup.creawmerl.platform.participants.service.participant.ParticipantFieldService;
import com.egroup.creawmerl.platform.participants.service.participant.ParticipantRegistrationService;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The field app's participant routes: register from the device, search the whole organisation, check for
 * duplicates before registering, and read one participant with their sensitive values.
 *
 * <p>Served at {@code /field/participants} (mobile contract, Participants).
 */
@RestController
@RequestMapping("/field/participants")
@RequiredArgsConstructor
public class ParticipantFieldController {

    private final ParticipantRegistrationService registrationService;
    private final ParticipantFieldService fieldService;

    /** 201 for a new registration, 200 with the same participant when the {@code clientId} was already registered. */
    @PostMapping
    public ResponseEntity<ResponseDto> registerParticipant(@Valid @RequestBody final RegisterParticipantDto body) {
        FieldRegistrationDto registration = registrationService.registerFromField(body);
        return registration.created() ? ResponseUtils.created(registration.participant()) : ResponseUtils.ok(registration.participant());
    }

    @GetMapping
    public ResponseEntity<ResponseDto> searchParticipants(@Valid @ModelAttribute final FieldParticipantFiltersDto filters) {
        return ResponseUtils.ok(fieldService.searchParticipants(filters));
    }

    @GetMapping("/duplicates")
    public ResponseEntity<ResponseDto> findDuplicates(@RequestParam(required = false) final String identifier) {
        return ResponseUtils.ok(fieldService.findDuplicates(identifier));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getParticipant(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(fieldService.getParticipant(id));
    }
}

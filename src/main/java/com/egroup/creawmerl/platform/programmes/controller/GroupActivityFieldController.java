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
@RequestMapping("/field/groups/{id}")
@RequiredArgsConstructor
public class GroupActivityFieldController {
    private final GroupSessionCaptureService sessions;
    private final GroupAttendanceCaptureService attendance;
    private final GroupActivityQueryService queries;

    @PostMapping("/srhr-sessions")
    public ResponseEntity<ResponseDto> srhr(@PathVariable @Positive final int id, @Valid @RequestBody final SrhrGroupSessionRequestDto dto) {
        var result = sessions.captureSrhrSession(id, dto);
        return result.isCreated() ? ResponseUtils.created(result.getRecord()) : ResponseUtils.ok(result.getRecord());
    }
    @PostMapping("/wee-training-sessions")
    public ResponseEntity<ResponseDto> wee(@PathVariable @Positive final int id, @Valid @RequestBody final WeeGroupTrainingSessionRequestDto dto) {
        var result = sessions.captureWeeSession(id, dto);
        return result.isCreated() ? ResponseUtils.created(result.getRecord()) : ResponseUtils.ok(result.getRecord());
    }
    @PostMapping("/attendance")
    public ResponseEntity<ResponseDto> attendance(@PathVariable @Positive final int id, @Valid @RequestBody final GroupAttendanceRequestDto dto) {
        var result = attendance.captureAttendance(id, dto);
        return result.isCreated() ? ResponseUtils.created(result.getRecord()) : ResponseUtils.ok(result.getRecord());
    }
    @GetMapping("/records")
    public ResponseEntity<ResponseDto> list(@PathVariable @Positive final int id, @Valid @ModelAttribute final GroupActivityFiltersDto filters) {
        return ResponseUtils.ok(queries.listRecords(id, filters));
    }
}

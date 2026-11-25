package com.egroup.creawmerl.platform.programmes.controller;

import com.egroup.creawmerl.platform.programmes.dto.CreateAttendanceDto;
import com.egroup.creawmerl.platform.programmes.service.AttendanceService;
import com.egroup.creawmerl.shared.dto.*;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/pillars/{pillar}/activity-sessions/{id}/attendees")
@RequiredArgsConstructor
public class AttendanceController {
    private final AttendanceService attendance;

    @GetMapping
    public ResponseEntity<ResponseDto> list(@PathVariable final String pillar, @PathVariable @Positive final int id,
                                           @RequestParam(defaultValue = "false") final boolean includeDeleted,
                                           @Valid @ModelAttribute final FiltersDto filters) {
        return ResponseUtils.ok(attendance.listAttendance(pillar, id, includeDeleted, filters));
    }
    @PostMapping
    public ResponseEntity<ResponseDto> add(@PathVariable final String pillar, @PathVariable @Positive final int id,
                                          @Valid @RequestBody final CreateAttendanceDto dto) {
        return ResponseUtils.created(attendance.addAttendance(pillar, id, dto));
    }
    @DeleteMapping("/{attendanceId}")
    public ResponseEntity<ResponseDto> delete(@PathVariable final String pillar, @PathVariable @Positive final int id,
                                             @PathVariable @Positive final int attendanceId) {
        return ResponseUtils.ok(attendance.deleteAttendance(pillar, id, attendanceId));
    }
    @PostMapping("/{attendanceId}/restore")
    public ResponseEntity<ResponseDto> restore(@PathVariable final String pillar, @PathVariable @Positive final int id,
                                              @PathVariable @Positive final int attendanceId) {
        return ResponseUtils.ok(attendance.restoreAttendance(pillar, id, attendanceId));
    }
}

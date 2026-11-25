package com.egroup.creawmerl.pillars.wee.controller;

import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import com.egroup.creawmerl.pillars.wee.dto.CreateGrantReportDto;
import com.egroup.creawmerl.pillars.wee.service.GrantReportUpdateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/grants")
@RequiredArgsConstructor
public class GrantReportController {
    private final GrantReportUpdateService updates;

    @PostMapping(params = "table=grant_report")
    public ResponseEntity<ResponseDto> createGrantReport(@Valid @RequestBody final CreateGrantReportDto request) {
        return ResponseUtils.created(updates.createGrantReport(request));
    }
}

package com.egroup.creawmerl.platform.audit.controller;

import com.egroup.creawmerl.platform.audit.dto.AuditLogFiltersDto;
import com.egroup.creawmerl.platform.audit.service.AuditLogService;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lets auditors read the audit trail: a filtered page of entries, or one entry. The trail is
 * read-only; any other method is a 422.
 *
 * <p>Served at {@code GET /audit-logs}, with {@code ?id=} for a single entry (portal contract, Audit log).
 */
@RestController
@RequiredArgsConstructor
public class AuditLogController {

    private final AuditLogService auditLogService;

    @GetMapping(value = "/audit-logs", params = "!id")
    public ResponseEntity<ResponseDto> listLogs(@Valid @ModelAttribute final AuditLogFiltersDto filters) {
        return ResponseUtils.ok(auditLogService.listLogs(filters));
    }

    /** {@code ?id=90} alone: one entry, 404 when missing. */
    @GetMapping(value = "/audit-logs", params = "id")
    public ResponseEntity<ResponseDto> getLog(@RequestParam @Positive final int id) {
        return ResponseUtils.ok(auditLogService.getLog(id));
    }
}

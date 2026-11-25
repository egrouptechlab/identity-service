package com.egroup.creawmerl.pillars.wros.controller;

import com.egroup.creawmerl.pillars.wros.service.AssessmentQueryService;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/pillars/wros/form-options")
@RequiredArgsConstructor
public class AssessmentFormOptionsController {

    private final AssessmentQueryService queryService;

    @GetMapping
    public ResponseEntity<ResponseDto> getFormOptions(@RequestParam final String form) {
        if (!"assessment".equals(form)) {
            throw ValidationException.field("form", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
        return ResponseUtils.ok(queryService.getFormOptions());
    }
}

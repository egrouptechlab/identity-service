package com.egroup.creawmerl.platform.usermanagement.controller;

import com.egroup.creawmerl.platform.usermanagement.dto.CreateUserServiceAssignmentDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UpdateStatusDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UserServiceAssignmentFiltersDto;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserServiceAssignmentService;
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

@RestController
@RequestMapping("/admin/service-assignments")
@RequiredArgsConstructor
public class UserServiceAssignmentController {

    private final UserServiceAssignmentService service;

    @GetMapping
    public ResponseEntity<ResponseDto> list(@Valid @ModelAttribute final UserServiceAssignmentFiltersDto filters) {
        return ResponseUtils.ok(service.listAssignments(filters));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> create(@Valid @RequestBody final CreateUserServiceAssignmentDto body) {
        return ResponseUtils.created(service.createAssignment(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> update(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateStatusDto body) {
        return ResponseUtils.ok(service.updateAssignment(id, body));
    }
}

package com.egroup.creawmerl.platform.people.controller;


import com.egroup.creawmerl.platform.people.dto.AssigneeFiltersDto;
import com.egroup.creawmerl.platform.people.model.AssigneeRole;
import com.egroup.creawmerl.platform.people.service.assignee.AssigneeService;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lists the people a record can be assigned to in a given role, such as the counselor on a
 * counseling session or the advocate on a legal case. Each list holds the CREAW staff with the
 * matching user role at the pillar, followed by the matching partner professionals.
 *
 * <p>Served at {@code /pillars/:pillar/assignees/:role} (portal contract, Assignees), one route per
 * {@link AssigneeRole}; {@code :pillar} is a pillar code or id. Shared by the portal and the field app.
 */
@RestController
@RequestMapping("/pillars/{pillar}/assignees")
@RequiredArgsConstructor
public class AssigneeController {

    private final AssigneeService assigneeService;

    @GetMapping("/facilitators")
    public ResponseEntity<ResponseDto> listFacilitators(@PathVariable final String pillar, @Valid @ModelAttribute final AssigneeFiltersDto filters) {
        return ResponseUtils.ok(assigneeService.listAssignees(pillar, AssigneeRole.FACILITATOR, filters));
    }

    @GetMapping("/trainers")
    public ResponseEntity<ResponseDto> listTrainers(@PathVariable final String pillar, @Valid @ModelAttribute final AssigneeFiltersDto filters) {
        return ResponseUtils.ok(assigneeService.listAssignees(pillar, AssigneeRole.TRAINER, filters));
    }

    @GetMapping("/counsellors")
    public ResponseEntity<ResponseDto> listCounsellors(@PathVariable final String pillar, @Valid @ModelAttribute final AssigneeFiltersDto filters) {
        return ResponseUtils.ok(assigneeService.listAssignees(pillar, AssigneeRole.COUNSELLOR, filters));
    }

    @GetMapping("/advocates")
    public ResponseEntity<ResponseDto> listAdvocates(@PathVariable final String pillar, @Valid @ModelAttribute final AssigneeFiltersDto filters) {
        return ResponseUtils.ok(assigneeService.listAssignees(pillar, AssigneeRole.ADVOCATE, filters));
    }

    @GetMapping("/mediators")
    public ResponseEntity<ResponseDto> listMediators(@PathVariable final String pillar, @Valid @ModelAttribute final AssigneeFiltersDto filters) {
        return ResponseUtils.ok(assigneeService.listAssignees(pillar, AssigneeRole.MEDIATOR, filters));
    }
}

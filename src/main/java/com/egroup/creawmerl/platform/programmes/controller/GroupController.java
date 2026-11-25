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
@RequestMapping("/pillars/{pillar}/groups")
@RequiredArgsConstructor
public class GroupController {
    private final GroupQueryService queries;
    private final GroupApprovalService approvals;
    private final GroupMemberService members;

    @GetMapping
    public ResponseEntity<ResponseDto> list(@PathVariable final String pillar, @Valid @ModelAttribute final GroupFiltersDto filters) {
        return ResponseUtils.ok(queries.listGroups(pillar, filters));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> get(@PathVariable final String pillar, @PathVariable @Positive final int id) {
        return ResponseUtils.ok(queries.getGroup(pillar, id));
    }
    @PostMapping("/{id}/approve")
    public ResponseEntity<ResponseDto> approve(@PathVariable final String pillar, @PathVariable @Positive final int id) {
        return ResponseUtils.ok(approvals.approve(pillar, id));
    }
    @PostMapping("/{id}/reject")
    public ResponseEntity<ResponseDto> reject(@PathVariable final String pillar, @PathVariable @Positive final int id,
                                             @Valid @RequestBody final GroupRejectionDto dto) {
        return ResponseUtils.ok(approvals.reject(pillar, id, dto));
    }
    @PostMapping("/{id}/members")
    public ResponseEntity<ResponseDto> addMember(@PathVariable final String pillar, @PathVariable @Positive final int id,
                                                @org.springframework.validation.annotation.Validated({jakarta.validation.groups.Default.class, GroupMemberAddition.class})
                                                @RequestBody final GroupMemberRequestDto dto) {
        return ResponseUtils.created(members.addMember(pillar, id, dto));
    }
    @PatchMapping("/{id}/members/{memberId}")
    public ResponseEntity<ResponseDto> updateMember(@PathVariable final String pillar, @PathVariable @Positive final int id,
                                                   @PathVariable @Positive final int memberId,
                                                   @Valid @RequestBody final UpdateGroupMemberDto dto) {
        return ResponseUtils.ok(members.updateMember(pillar, id, memberId, dto));
    }
}

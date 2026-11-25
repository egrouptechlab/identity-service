package com.egroup.creawmerl.platform.programmes.controller;

import com.egroup.creawmerl.platform.programmes.dto.CreateActivityTopicDto;
import com.egroup.creawmerl.platform.programmes.dto.UpdateActivityTopicDto;
import com.egroup.creawmerl.platform.programmes.service.ActivityTopicService;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Activity topics under {@code /activity-topics} (portal contract, Lookups). */
@RestController
@RequestMapping("/activity-topics")
@RequiredArgsConstructor
public class ActivityTopicController {

    private final ActivityTopicService activityTopicService;

    @GetMapping
    public ResponseEntity<ResponseDto> listActivityTopics(@Valid @ModelAttribute final LookupFiltersDto filters) {
        return ResponseUtils.ok(activityTopicService.listActivityTopics(filters));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> createActivityTopic(@Valid @RequestBody final CreateActivityTopicDto body) {
        return ResponseUtils.created(activityTopicService.createActivityTopic(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> updateActivityTopic(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateActivityTopicDto body) {
        return ResponseUtils.ok(activityTopicService.updateActivityTopic(id, body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ResponseDto> deleteActivityTopic(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(activityTopicService.deleteActivityTopic(id));
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<ResponseDto> restoreActivityTopic(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(activityTopicService.restoreActivityTopic(id));
    }
}

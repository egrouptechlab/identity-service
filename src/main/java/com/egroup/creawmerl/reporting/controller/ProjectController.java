package com.egroup.creawmerl.reporting.controller;

import com.egroup.creawmerl.platform.projects.dto.CreateProjectDto;
import com.egroup.creawmerl.platform.projects.dto.ProjectFiltersDto;
import com.egroup.creawmerl.platform.projects.dto.UpdateProjectDto;
import com.egroup.creawmerl.reporting.service.project.ProjectUpdateService;
import com.egroup.creawmerl.reporting.service.project.ProjectReadService;
import com.egroup.creawmerl.shared.dto.FieldErrorDto;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;
import java.util.Arrays;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/projects")
@RequiredArgsConstructor
public class ProjectController {

    private static final Set<String> PROJECT_INCLUDES =
            Set.of("applications", "awards", "disbursements", "reports");

    private final ProjectReadService projectReadService;
    private final ProjectUpdateService projectUpdateService;

    @GetMapping
    public ResponseEntity<ResponseDto> listProjects(@Valid @ModelAttribute final ProjectFiltersDto filters) {
        return ResponseUtils.ok(projectReadService.listProjects(filters));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getProject(@PathVariable @Positive final Integer id,
                                                  @RequestParam(required = false) final String include) {
        if (include != null) {
            Set<String> includes = Arrays.stream(include.split(",", -1)).collect(Collectors.toSet());
            if (!PROJECT_INCLUDES.containsAll(includes)) {
                throw new ValidationException(UserMessages.INVALID_INPUT,
                        java.util.List.of(new FieldErrorDto("include", FieldErrorDto.INVALID, UserMessages.UNKNOWN_INCLUDE)));
            }
            throw ValidationException.field("include", "Project detail includes are not available yet.");
        }
        return ResponseUtils.ok(projectReadService.getProject(id));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> createProject(@Valid @RequestBody final CreateProjectDto body) {
        return ResponseUtils.created(projectUpdateService.createProject(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> updateProject(@PathVariable @Positive final Integer id,
                                                     @Valid @RequestBody final UpdateProjectDto body) {
        return ResponseUtils.ok(projectUpdateService.updateProject(id, body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ResponseDto> deleteProject(@PathVariable @Positive final Integer id) {
        return ResponseUtils.ok(projectUpdateService.deleteProject(id));
    }
}

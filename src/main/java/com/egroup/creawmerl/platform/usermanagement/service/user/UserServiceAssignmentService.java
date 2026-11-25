package com.egroup.creawmerl.platform.usermanagement.service.user;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.usermanagement.dto.CreateUserServiceAssignmentDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UpdateStatusDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UserServiceAssignmentFiltersDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UserServiceAssignmentResponseDto;
import com.egroup.creawmerl.platform.usermanagement.mapper.UserServiceAssignmentMapper;
import com.egroup.creawmerl.platform.usermanagement.model.User;
import com.egroup.creawmerl.platform.usermanagement.model.UserServiceAssignment;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.UserServiceAssignmentRepository;
import com.egroup.creawmerl.platform.usermanagement.service.access.AccessAdministrationService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarDirectory;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
import java.util.stream.Collectors;
import static com.egroup.creawmerl.shared.lookup.LookupRules.applyStatus;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceAssignmentService {

    private final UserServiceAssignmentRepository assignmentRepository;
    private final UserRepository userRepository;
    private final PillarDirectory pillarDirectory;
    private final AccessAdministrationService accessAdministrationService;
    private final UserServiceAssignmentMapper mapper;

    @Transactional(readOnly = true)
    public PaginatedResponseDto<UserServiceAssignmentResponseDto> listAssignments(final UserServiceAssignmentFiltersDto filters) {
        var page = assignmentRepository.findWithFilters(filters, filters.toPageable());
        Map<Integer, String> users = userRepository.findAllById(page.map(UserServiceAssignment::getUserId).toList())
                .stream().collect(Collectors.toMap(User::getId, User::getFullName));
        Map<Integer, String> pillars = pillarDirectory.findNamesById();
        return PaginatedResponseDto.from(page, row -> mapper.toDto(row, users.get(row.getUserId()), pillars.get(row.getPillarId())));
    }

    @Auditable
    @Transactional
    public UserServiceAssignmentResponseDto createAssignment(final CreateUserServiceAssignmentDto dto) {
        accessAdministrationService.requireManagedTarget(dto.userId());
        User user = requireEnabledUser(dto.userId());
        requireActivePillar(dto.pillarId());
        if (assignmentRepository.findByUserIdAndPillarIdAndServiceCode(dto.userId(), dto.pillarId(), dto.serviceCode()).isPresent()) {
            throw ValidationException.duplicate("service_code", "This service assignment already exists. Switch the existing assignment back on instead.");
        }
        UserServiceAssignment row = new UserServiceAssignment();
        row.setUserId(dto.userId());
        row.setPillarId(dto.pillarId());
        row.setServiceCode(dto.serviceCode());
        assignmentRepository.saveAndFlush(row);
        log.info("[USER_SERVICE][Create] service assigned: assignmentId={}, userId={}, pillarId={}, serviceCode={}", row.getId(), row.getUserId(), row.getPillarId(), row.getServiceCode());
        return mapper.toDto(row, user.getFullName(), pillarDirectory.findNamesById().get(row.getPillarId()));
    }

    @Auditable(payloadIndex = 1)
    @Transactional
    public UserServiceAssignmentResponseDto updateAssignment(final int id, final UpdateStatusDto dto) {
        UserServiceAssignment row = assignmentRepository.findById(id)
                .filter(assignment -> !assignment.isDeleted()).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        accessAdministrationService.requireManagedTarget(row.getUserId());
        User user = userRepository.findById(row.getUserId()).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        if (dto.status() == RecordStatus.ACTIVE) {
            requireEnabledUser(row.getUserId());
            requireActivePillar(row.getPillarId());
        }
        applyStatus(row, dto.status(), null, null);
        assignmentRepository.saveAndFlush(row);
        log.info("[USER_SERVICE][Change] service assignment updated: assignmentId={}, userId={}, status={}", id, row.getUserId(), row.getStatus());
        return mapper.toDto(row, user.getFullName(), pillarDirectory.findNamesById().get(row.getPillarId()));
    }

    private User requireEnabledUser(final int id) {
        return userRepository.findById(id).filter(User::isEnabled)
                .orElseThrow(() -> ValidationException.field("user_id", "Choose an active user."));
    }

    private void requireActivePillar(final int id) {
        if (!pillarDirectory.isActive(id)) throw ValidationException.field("pillar_id", "Choose an active pillar.");
    }
}

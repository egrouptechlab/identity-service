package com.egroup.creawmerl.platform.usermanagement.service.user;

import com.egroup.creawmerl.platform.usermanagement.dto.StaffMemberDto;
import com.egroup.creawmerl.platform.usermanagement.mapper.UserMapper;
import com.egroup.creawmerl.platform.usermanagement.model.User;
import com.egroup.creawmerl.platform.usermanagement.model.StaffServiceCode;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Staff names for other modules: the actor names on audit and admin rows, a name search, and the
 * staff who can be assigned to a record (explicit service eligibility and record access).
 * Names and titles only, never contact details.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserDirectoryService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    /** Full names by user id, retired users included. */
    public Map<Integer, String> findFullNames(final Collection<Integer> userIds) {
        return userRepository.findAllById(userIds).stream().collect(Collectors.toMap(User::getId, User::getFullName));
    }

    /** Ids of users whose first, middle or last name contains {@code text}, ignoring case. */
    public Set<Integer> findUserIdsByName(final String text) {
        return Set.copyOf(userRepository.findIdsWithNameContaining(text));
    }

    /** Active, explicitly assigned service providers who also hold RECORD_READ in the pillar. */
    public List<StaffMemberDto> listActiveServiceProviders(final Collection<StaffServiceCode> serviceCodes, final int pillarId, final String search) {
        return userRepository.findActiveServiceProviders(serviceCodes, pillarId, toNamePattern(search)).stream()
                .map(userMapper::toStaffMemberDto)
                .sorted(Comparator.comparing(StaffMemberDto::name))
                .toList();
    }

    private static String toNamePattern(final String search) {
        return search == null || search.isBlank() ? null : "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
    }
}

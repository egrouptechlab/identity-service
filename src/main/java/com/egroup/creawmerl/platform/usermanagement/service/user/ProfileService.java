package com.egroup.creawmerl.platform.usermanagement.service.user;

import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.UnauthorizedException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.dto.GrantResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.ProfileResponseDto;
import com.egroup.creawmerl.platform.usermanagement.mapper.UserMapper;
import com.egroup.creawmerl.platform.usermanagement.model.User;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRepository;
import com.egroup.creawmerl.platform.usermanagement.service.access.GrantResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Builds the signed-in user's own profile for {@code /auth/me}: their row, effective grants and role names. */
@Service
@RequiredArgsConstructor
public class ProfileService {

    static final String NO_ACCESS_MESSAGE = "Your account has no access yet. Ask your administrator.";

    private final UserRepository userRepository;
    private final GrantResolver grantResolver;
    private final UserMapper userMapper;

    /**
     * The user's own row (unmasked, without {@code password_hash}), grants and roles.
     *
     * @throws ForbiddenException when the user has no active grants: the client then logs out the
     *                            new tokens and tells the user to ask an administrator
     */
    @Transactional(readOnly = true)
    public ProfileResponseDto getProfile(final int userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new UnauthorizedException(UserMessages.SESSION_ENDED));
        List<GrantResponseDto> grants = grantResolver.resolveAuthority(userId).toGrants();
        if (grants.isEmpty()) {
            throw new ForbiddenException(NO_ACCESS_MESSAGE);
        }
        return userMapper.toProfileDto(user, grants, grantResolver.findRoleNames(userId));
    }
}

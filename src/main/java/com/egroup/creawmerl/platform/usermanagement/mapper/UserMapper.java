package com.egroup.creawmerl.platform.usermanagement.mapper;

import com.egroup.creawmerl.shared.util.Masking;
import com.egroup.creawmerl.platform.usermanagement.dto.GrantResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.ProfileResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.StaffMemberDto;
import com.egroup.creawmerl.platform.usermanagement.dto.ProfileUserResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UserListItemResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UserResponseDto;
import com.egroup.creawmerl.platform.usermanagement.model.User;
import org.springframework.stereotype.Component;

import java.util.List;

/** Translates {@link User} rows into their API shapes. {@code password_hash} is never copied. */
@Component
public class UserMapper {

    /** The full row, contacts unmasked: for the user themselves and for audit states. */
    public UserResponseDto toDto(final User user) {
        return UserResponseDto.builder()
                .id(user.getId())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .status(user.getStatus())
                .statusDescription(user.getStatusDescription())
                .deleted(user.isDeleted())
                .firstName(user.getFirstName())
                .middleName(user.getMiddleName())
                .lastName(user.getLastName())
                .username(user.getUsername())
                .phoneNumber(user.getPhoneNumber())
                .email(user.getEmail())
                .title(user.getTitle())
                .offlineSavingAllowed(user.isOfflineSavingAllowed())
                .passwordChangeRequired(user.isPasswordChangeRequired())
                .build();
    }

    /** The row as {@code viewerId} may see it: another person's phone and email are masked. */
    public UserResponseDto toDtoForViewer(final User user, final int viewerId) {
        UserResponseDto dto = toDto(user);
        if (dto.getId() == viewerId) {
            return dto;
        }
        return dto.toBuilder()
                .phoneNumber(Masking.maskPhone(dto.getPhoneNumber()))
                .email(Masking.maskEmail(dto.getEmail()))
                .build();
    }

    /** A user list row: the row as the viewer sees it, plus the contract's derived fields. */
    public UserListItemResponseDto toListItemDto(final UserResponseDto user, final String roleNames, final String scopeNames,
                                                 final int activeRoleCount) {
        return UserListItemResponseDto.builder()
                .id(user.getId())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .status(user.getStatus())
                .statusDescription(user.getStatusDescription())
                .deleted(user.isDeleted())
                .firstName(user.getFirstName())
                .middleName(user.getMiddleName())
                .lastName(user.getLastName())
                .username(user.getUsername())
                .phoneNumber(user.getPhoneNumber())
                .email(user.getEmail())
                .title(user.getTitle())
                .offlineSavingAllowed(user.isOfflineSavingAllowed())
                .passwordChangeRequired(user.isPasswordChangeRequired())
                .roleNames(roleNames)
                .scopeNames(scopeNames)
                .activeRoleCount(activeRoleCount)
                .build();
    }

    /** {@code GET /auth/me}: the user's own row, grants and role names. */
    public ProfileResponseDto toProfileDto(final User user, final List<GrantResponseDto> grants, final List<String> roles) {
        ProfileUserResponseDto row = ProfileUserResponseDto.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .middleName(user.getMiddleName())
                .lastName(user.getLastName())
                .username(user.getUsername())
                .email(user.getEmail())
                .phoneNumber(user.getPhoneNumber())
                .title(user.getTitle())
                .offlineSavingAllowed(user.isOfflineSavingAllowed())
                .passwordChangeRequired(user.isPasswordChangeRequired())
                .status(user.getStatus())
                .build();
        return new ProfileResponseDto(row, grants, roles);
    }

    /** A user as an assignee list shows them; {@code title} may be {@code null}. */
    public StaffMemberDto toStaffMemberDto(final User user) {
        return new StaffMemberDto(user.getId(), user.getFullName(), user.getTitle());
    }
}

package com.egroup.creawmerl.platform.usermanagement.dto;

import java.util.List;

/** The signed-in user's own profile: their row, effective grants and active role names ({@code GET /auth/me}). */
public record ProfileResponseDto(ProfileUserResponseDto user, List<GrantResponseDto> grants, List<String> roles) {
}

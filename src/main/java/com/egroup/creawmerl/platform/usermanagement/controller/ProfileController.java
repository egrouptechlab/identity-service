package com.egroup.creawmerl.platform.usermanagement.controller;

import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import com.egroup.creawmerl.platform.usermanagement.service.user.ProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The signed-in user's own profile. The path stays {@code /auth/me}, as both contracts define it,
 * but the data is the user's, so it lives in usermanagement. Any signed-in user may call it; no
 * admin permission is needed.
 */
@RestController
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    /** The user row, effective grants and active role names; 403 when the user has no active grants. */
    @GetMapping("/auth/me")
    public ResponseEntity<ResponseDto> getProfile() {
        return ResponseUtils.ok(profileService.getProfile(CurrentUser.requireId()));
    }
}

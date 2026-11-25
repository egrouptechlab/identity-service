package com.egroup.creawmerl.platform.usermanagement.controller;

import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import com.egroup.creawmerl.platform.usermanagement.dto.CreateUserDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UpdateUserDto;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserUpdateService;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserQueryService;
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

/**
 * Manages staff accounts: the user list, creating and editing users, and the two catalogues the
 * access screens use ({@code ?catalog=access}, {@code ?catalog=pillars}). Which roles a user holds
 * is {@link UserRoleController}.
 *
 * <p>Served at {@code /admin/users} (portal contract, Admin › Users). Spring routes a request with a
 * {@code catalog} selector to the mapping that names it, so the plain handlers need no {@code params}.
 */
@RestController
@RequestMapping("/admin/users")
@RequiredArgsConstructor
public class UserController {

    private final UserQueryService userQueryService;
    private final UserUpdateService userUpdateService;

    @GetMapping
    public ResponseEntity<ResponseDto> listUsers(@Valid @ModelAttribute final FiltersDto filters) {
        return ResponseUtils.ok(userQueryService.listUsers(filters));
    }

    @GetMapping(params = "catalog=access")
    public ResponseEntity<ResponseDto> getAccessCatalog() {
        return ResponseUtils.ok(userQueryService.getAccessCatalog());
    }

    @GetMapping(params = "catalog=pillars")
    public ResponseEntity<ResponseDto> getPillarCatalog() {
        return ResponseUtils.ok(userQueryService.getPillarCatalog());
    }

    @PostMapping
    public ResponseEntity<ResponseDto> createUser(@Valid @RequestBody final CreateUserDto body) {
        return ResponseUtils.created(userUpdateService.createUser(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> updateUser(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateUserDto body) {
        return ResponseUtils.ok(userUpdateService.updateUser(id, body));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ResponseDto> deleteUser(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(userUpdateService.deleteUser(id));
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<ResponseDto> restoreUser(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(userUpdateService.restoreUser(id));
    }
}

package com.egroup.creawmerl.platform.usermanagement.repository;

import com.egroup.creawmerl.platform.usermanagement.model.RolePermission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Queries on the {@code role_permission} table. */
public interface RolePermissionRepository extends JpaRepository<RolePermission, Integer> {

    List<RolePermission> findByRoleId(Integer roleId);

    Optional<RolePermission> findByRoleIdAndPermissionId(Integer roleId, Integer permissionId);
}

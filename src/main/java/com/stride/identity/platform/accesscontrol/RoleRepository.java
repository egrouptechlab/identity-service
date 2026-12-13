package com.stride.identity.platform.accesscontrol;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

/** Spring Data repository for named platform roles. */
public interface RoleRepository extends JpaRepository<Role, Long> {
    Optional<Role> findByCodeAndDeletedFalse(String code);
    List<Role> findByCodeInAndDeletedFalse(List<String> codes);
    List<Role> findByDeletedFalse();
}

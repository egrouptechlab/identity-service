package com.egroup.creawmerl.platform.usermanagement.repository;

import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.platform.usermanagement.model.User;
import com.egroup.creawmerl.platform.usermanagement.model.StaffServiceCode;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Queries on the {@code user} table: sign-in, admin lists, names and eligible service providers. */
public interface UserRepository extends JpaRepository<User, Integer> {

    /** Sign-in lookup: username or email, ignoring case. Usernames can't contain {@code @}, so the two never collide. */
    @Query("select u from User u where lower(u.username) = lower(:identifier) or lower(u.email) = lower(:identifier)")
    Optional<User> findByUsernameOrEmail(@Param("identifier") String identifier);

    Optional<User> findByEmailIgnoreCase(String email);

    /** Users that aren't deleted, by optional status and a search on names, username and email. */
    @Query("""
            select u from User u
            where u.deleted = false
              and (:#{#filters.status} is null or u.status = :#{#filters.status})
              and (:#{#filters.searchPattern()} is null
                   or lower(u.firstName) like :#{#filters.searchPattern()}
                   or lower(u.lastName) like :#{#filters.searchPattern()}
                   or lower(u.username) like :#{#filters.searchPattern()}
                   or lower(u.email) like :#{#filters.searchPattern()})
            """)
    Page<User> findWithFilters(@Param("filters") FiltersDto filters, Pageable pageable);

    /** Ids of users, retired included, whose first, middle or last name contains {@code text}, ignoring case. */
    @Query("""
            select u.id from User u
            where lower(u.firstName) like lower(concat('%', :text, '%'))
               or lower(u.middleName) like lower(concat('%', :text, '%'))
               or lower(u.lastName) like lower(concat('%', :text, '%'))
            """)
    List<Integer> findIdsWithNameContaining(@Param("text") String text);

    /**
     * Service eligibility and RECORD_READ are independent requirements, both for this pillar.
     */
    @Query("""
            select distinct u from User u, UserServiceAssignment sa, UserRole ur, Role r, RolePermission rp, Permission p
            where sa.userId = u.id and sa.pillarId = :pillarId and sa.serviceCode in :serviceCodes
              and sa.deleted = false and sa.status = 'ACTIVE'
              and ur.userId = u.id and r.id = ur.roleId
              and rp.roleId = r.id and p.id = rp.permissionId and p.code = 'RECORD_READ'
              and rp.deleted = false and rp.status = 'ACTIVE' and p.deleted = false and p.status = 'ACTIVE'
              and ur.deleted = false and ur.status = 'ACTIVE' and r.deleted = false and r.status = 'ACTIVE'
              and (ur.pillarId is null or ur.pillarId = :pillarId)
              and u.deleted = false and u.status = 'ACTIVE'
              and (:pattern is null or lower(u.firstName) like :pattern or lower(u.middleName) like :pattern
                   or lower(u.lastName) like :pattern)
            """)
    List<User> findActiveServiceProviders(@Param("serviceCodes") Collection<StaffServiceCode> serviceCodes, @Param("pillarId") int pillarId, @Param("pattern") String pattern);

    /** Counts retired users too: they keep their username reserved. */
    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Integer id);

    boolean existsByUsernameIgnoreCaseAndIdNot(String username, Integer id);
}

package com.egroup.creawmerl.platform.programmes.repository;

import com.egroup.creawmerl.platform.programmes.model.ActivityAttendance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import java.util.List;

public interface ActivityAttendanceRepository extends JpaRepository<ActivityAttendance, Integer> {
    long countBySessionIdAndDeletedFalse(int sessionId);
    @Query("""
            select (count(x) > 0) from ActivityAttendance x
            left join ProgrammeGroupMember m on m.id = x.groupMemberId
            where x.sessionId = :session and (x.participantId = :participant or m.participantId = :participant)
            """)
    boolean existsBySessionAndRegisteredParticipant(@Param("session") int sessionId, @Param("participant") int participantId);
    boolean existsBySessionIdAndGroupMemberId(int sessionId, int groupMemberId);
    boolean existsBySessionIdAndAttendeeNameIgnoreCase(int sessionId, String name);
    List<ActivityAttendance> findBySourceClientIdOrderById(String clientId);
    @Query("select x from ActivityAttendance x where x.sessionId = :session and (:includeDeleted = true or x.deleted = false)")
    Page<ActivityAttendance> findWithFilters(@Param("session") int session, @Param("includeDeleted") boolean includeDeleted, Pageable pageable);
}

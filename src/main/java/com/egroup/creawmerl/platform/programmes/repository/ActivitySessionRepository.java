package com.egroup.creawmerl.platform.programmes.repository;

import com.egroup.creawmerl.platform.programmes.model.ActivitySession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import jakarta.persistence.LockModeType;
import com.egroup.creawmerl.platform.programmes.dto.SessionFiltersDto;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ActivitySessionRepository extends JpaRepository<ActivitySession, Integer> {
    long countByGroupIdAndDeletedFalse(int groupId);
    /**
     * Live sessions on or after {@code since} the participant attended, in person or as a group member
     * (WEE attendance names the member, SRHR the participant).
     */
    @Query("""
            select distinct s from ActivitySession s, ActivityAttendance a
            left join ProgrammeGroupMember m on m.id = a.groupMemberId
            where a.sessionId = s.id and a.deleted = false
              and (a.participantId = :participantId or m.participantId = :participantId)
              and s.deleted = false and s.status = 'ACTIVE' and s.sessionDate >= :since
            """)
    List<ActivitySession> findAttendedBy(@Param("participantId") int participantId, @Param("since") LocalDate since);
    Optional<ActivitySession> findByClientId(String clientId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select x from ActivitySession x where x.id = :id")
    Optional<ActivitySession> findLockedById(@Param("id") int id);
    @Query(value = """
            select records.sessionId, records.formCode, records.clientId from (
                select s.id as sessionId, s.id as receiptId, s.client_id as clientId,
                    case when s.training_module_code is null then 'SRHR_GROUP_SESSION' else 'WEE_TRAINING_SESSION' end as formCode
                from activity_session s
                where s.group_id = :groupId and s.is_deleted = false and s.client_id is not null
                union all
                select a.session_id as sessionId, min(a.id) as receiptId, a.source_client_id as clientId, 'GROUP_ATTENDANCE' as formCode
                from activity_attendance a join activity_session s on s.id = a.session_id
                where s.group_id = :groupId and s.is_deleted = false and a.source_client_id is not null
                group by a.session_id, a.source_client_id
            ) records
            where (:formCode is null or records.formCode = :formCode)
            order by records.receiptId, records.formCode, records.clientId
            """, countQuery = """
            select count(*) from (
                select case when s.training_module_code is null then 'SRHR_GROUP_SESSION' else 'WEE_TRAINING_SESSION' end as formCode
                from activity_session s
                where s.group_id = :groupId and s.is_deleted = false and s.client_id is not null
                union all
                select 'GROUP_ATTENDANCE' as formCode
                from activity_attendance a join activity_session s on s.id = a.session_id
                where s.group_id = :groupId and s.is_deleted = false and a.source_client_id is not null
                group by a.session_id, a.source_client_id
            ) records where (:formCode is null or records.formCode = :formCode)
            """, nativeQuery = true)
    Page<GroupActivityRecordIndex> findGroupRecords(@Param("groupId") int groupId, @Param("formCode") String formCode, Pageable pageable);
    @Query("""
            select x from ActivitySession x where x.pillarId = :pillar
            and (:#{#filters.includeDeleted} = true or x.deleted = false)
            and (:#{#filters.activityTypeId} is null or x.activityTypeId = :#{#filters.activityTypeId})
            and (:#{#filters.groupId} is null or x.groupId = :#{#filters.groupId})
            and (:#{#filters.enrollmentId} is null or x.enrollmentId = :#{#filters.enrollmentId})
            and (:#{#filters.from} is null or x.sessionDate >= :#{#filters.from})
            and (:#{#filters.to} is null or x.sessionDate <= :#{#filters.to})
            and (:#{#filters.searchPattern()} is null or lower(x.contentSummary) like :#{#filters.searchPattern()})
            """)
    Page<ActivitySession> findWithFilters(@Param("pillar") int pillar, @Param("filters") SessionFiltersDto filters, Pageable pageable);
}

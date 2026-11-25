package com.egroup.creawmerl.platform.programmes.repository;

import com.egroup.creawmerl.platform.programmes.model.ProgrammeGroupMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface ProgrammeGroupMemberRepository extends JpaRepository<ProgrammeGroupMember, Integer> {
    List<ProgrammeGroupMember> findByGroupIdAndDeletedFalseOrderById(int groupId);
    boolean existsByGroupIdAndParticipantId(int groupId, int participantId);
    @Query("""
            select count(x) from ProgrammeGroupMember x where x.groupId = :groupId
            and x.deleted = false and x.status = 'ACTIVE' and x.leftOn is null
            """)
    long countCurrentMembers(@Param("groupId") int groupId);
    /** The participant's live memberships that haven't ended. */
    @Query("""
            select x from ProgrammeGroupMember x where x.participantId = :participantId
            and x.deleted = false and x.status = 'ACTIVE' and x.leftOn is null
            """)
    List<ProgrammeGroupMember> findCurrentMemberships(@Param("participantId") int participantId);
}

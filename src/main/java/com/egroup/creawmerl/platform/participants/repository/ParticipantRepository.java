package com.egroup.creawmerl.platform.participants.repository;

import com.egroup.creawmerl.platform.participants.model.Participant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Participant rows. The portal list is built from specifications ({@code ParticipantListQuery}); the rest are named queries. */
public interface ParticipantRepository extends JpaRepository<Participant, Integer>, JpaSpecificationExecutor<Participant> {

    /** The registration a replayed app request already made. */
    Optional<Participant> findBySyncRef(String syncRef);

    /** Whether another live participant has this ID number, ignoring case; {@code excludedId} is the row being edited, or 0. */
    boolean existsByIdNumberIgnoreCaseAndDeletedFalseAndIdNot(String idNumber, Integer excludedId);

    /**
     * Sets the display id without loading the row again. A bulk update skips the entity listeners, so a
     * registration keeps its single audit {@code CREATE} row; the persistence context is cleared afterwards.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Participant p set p.creawId = :creawId where p.id = :id")
    void assignCreawId(@Param("id") int id, @Param("creawId") String creawId);

    /**
     * The field app's organisation-wide search: live participants whose name, CREAW ID, ID number or
     * phone contains {@code pattern} (lower case, with {@code %}), leaving out {@code excludedIds}.
     */
    @Query("""
            select p from Participant p
            where p.deleted = false
              and (:pattern is null or lower(p.firstName) like :pattern or lower(p.middleName) like :pattern
                   or lower(p.lastName) like :pattern or lower(p.creawId) like :pattern
                   or lower(p.idNumber) like :pattern or p.phoneNumber like :pattern)
              and p.id not in :excludedIds
            """)
    Page<Participant> search(@Param("pattern") String pattern, @Param("excludedIds") Collection<Integer> excludedIds, Pageable pageable);

    /** Ids of live participants whose name or CREAW ID contains {@code pattern} (lower case, with {@code %}). */
    @Query("""
            select p.id from Participant p
            where p.deleted = false
              and (lower(p.firstName) like :pattern or lower(p.middleName) like :pattern
                   or lower(p.lastName) like :pattern or lower(p.creawId) like :pattern)
            """)
    Set<Integer> findIdsMatching(@Param("pattern") String pattern);

    /** The distinct wards of these live participants. */
    @Query("select distinct p.wardId from Participant p where p.id in :ids and p.deleted = false and p.wardId is not null")
    Set<Integer> findWardIdsByIdIn(@Param("ids") Collection<Integer> ids);

    List<Participant> findByIdInAndDeletedFalse(Collection<Integer> ids);

    List<Participant> findByCreawIdIgnoreCaseAndDeletedFalse(String creawId);

    List<Participant> findByIdNumberIgnoreCaseAndDeletedFalse(String idNumber);

    /** Live participants whose ID number, upper-cased with spaces removed, is {@code normalisedIdNumber}. */
    @Query("select p from Participant p where p.deleted = false and replace(upper(p.idNumber), ' ', '') = :idNumber")
    List<Participant> findByNormalisedIdNumber(@Param("idNumber") String normalisedIdNumber);

    /** Candidates for a phone match; the caller compares the normalised numbers. */
    List<Participant> findByPhoneNumberEndingWithAndDeletedFalse(String lastDigits);
}

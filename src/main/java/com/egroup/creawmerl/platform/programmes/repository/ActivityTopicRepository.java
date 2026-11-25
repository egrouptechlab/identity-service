package com.egroup.creawmerl.platform.programmes.repository;

import com.egroup.creawmerl.platform.programmes.model.ActivityTopic;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Queries over {@code activity_topic}. */
public interface ActivityTopicRepository extends JpaRepository<ActivityTopic, Integer> {

    /** Rows by optional status, activity type and name search; deleted ones only when asked for. */
    @Query("""
            select x from ActivityTopic x
            where     (:#{#filters.includeDeleted} = true or x.deleted = false)
              and (:#{#filters.status} is null or x.status = :#{#filters.status})
              and (:#{#filters.searchPattern()} is null or lower(x.name) like :#{#filters.searchPattern()})
              and (:#{#filters.activityTypeId} is null or x.activityTypeId = :#{#filters.activityTypeId})
            """)
    Page<ActivityTopic> findWithFilters(@Param("filters") LookupFiltersDto filters, Pageable pageable);

    /** For the unique-name check: topic names are unique within their activity type. */
    Optional<ActivityTopic> findByActivityTypeIdAndNameIgnoreCase(Integer activityTypeId, String name);

    /** For code generation: codes are unique within the activity type. */
    boolean existsByActivityTypeIdAndCode(Integer activityTypeId, String code);
    Optional<ActivityTopic> findByActivityTypeIdAndCode(Integer activityTypeId, String code);

    /** Every row that isn't deleted, retired ones included, for the shared reference data. */
    List<ActivityTopic> findByDeletedFalseOrderBySequenceNoAscIdAsc();

    List<ActivityTopic> findByActivityTypeIdInAndStatusAndDeletedFalseOrderBySequenceNoAscIdAsc(Collection<Integer> activityTypeIds, String status);
}

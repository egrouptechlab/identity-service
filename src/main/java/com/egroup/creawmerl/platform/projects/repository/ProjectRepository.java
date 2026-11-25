package com.egroup.creawmerl.platform.projects.repository;

import com.egroup.creawmerl.platform.projects.model.Project;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.Collection;
import java.util.List;
import com.egroup.creawmerl.platform.projects.dto.ProjectFiltersDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Data access for {@code Project}. */
public interface ProjectRepository extends JpaRepository<Project, Integer> {

    /** The pillar's oldest project with {@code status} that isn't deleted. */
    Optional<Project> findFirstByPillarIdAndStatusAndDeletedFalseOrderByIdAsc(int pillarId, String status);

    Optional<Project> findByIdAndDeletedFalse(Integer id);

    @Query("""
            select p from Project p
            where p.deleted = false
              and (:#{#filters.status} is null or p.status = :#{#filters.status})
              and (:#{#filters.searchPattern()} is null
                   or lower(p.name) like :#{#filters.searchPattern()}
                   or lower(p.notes) like :#{#filters.searchPattern()})
              and (:#{#filters.pillarId} is null or p.pillarId = :#{#filters.pillarId})
              and (:allPillars = true or p.pillarId in :pillarIds)
            """)
    Page<Project> findWithFilters(@Param("filters") ProjectFiltersDto filters, @Param("allPillars") boolean allPillars,
                                  @Param("pillarIds") Collection<Integer> pillarIds, Pageable pageable);

    boolean existsByPillarIdAndNameIgnoreCase(Integer pillarId, String name);
    boolean existsByPillarIdAndNameIgnoreCaseAndIdNot(Integer pillarId, String name, Integer id);
    boolean existsByDonorIdAndDeletedFalse(Integer donorId);
    List<Project> findByDonorIdInAndDeletedFalseOrderByNameAscIdAsc(List<Integer> donorIds);
    List<Project> findByDeletedFalse();
    List<Project> findByDeletedFalseOrderByNameAscIdAsc();
    List<Project> findByDeletedFalseAndPillarId(Integer pillarId);
}

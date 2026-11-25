package com.egroup.creawmerl.platform.documents.repository;

import com.egroup.creawmerl.platform.documents.model.DocumentRequirement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/** Queries over {@code document_requirement}. */
public interface DocumentRequirementRepository extends JpaRepository<DocumentRequirement, Integer> {

    /** Every active requirement, in sort order, for all forms and pillars; callers filter to the form they need. */
    @Query("""
            select d from DocumentRequirement d
            where d.deleted = false and d.status = 'ACTIVE'
            order by d.sortOrder, d.id
            """)
    List<DocumentRequirement> findActive();
}

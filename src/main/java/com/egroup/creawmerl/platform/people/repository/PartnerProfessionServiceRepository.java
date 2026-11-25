package com.egroup.creawmerl.platform.people.repository;

import com.egroup.creawmerl.platform.people.model.PartnerProfessionService;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

/** Data access for {@code PartnerProfessionService}. */
public interface PartnerProfessionServiceRepository extends JpaRepository<PartnerProfessionService, Integer> {

    /** The services of the given professionals that aren't deleted; callers still check {@code isActive()}. */
    List<PartnerProfessionService> findByProfessionalIdInAndDeletedFalse(Collection<Integer> professionalIds);
}

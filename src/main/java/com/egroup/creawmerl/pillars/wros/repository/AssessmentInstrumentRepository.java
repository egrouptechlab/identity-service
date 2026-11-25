package com.egroup.creawmerl.pillars.wros.repository;

import com.egroup.creawmerl.pillars.wros.model.AssessmentInstrument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AssessmentInstrumentRepository extends JpaRepository<AssessmentInstrument, Integer> {

    Optional<AssessmentInstrument> findByIdAndDeletedFalseAndStatus(int id, String status);

    Optional<AssessmentInstrument> findByIdAndDeletedFalse(int id);

    List<AssessmentInstrument> findByDeletedFalseAndStatusOrderById(String status);
}

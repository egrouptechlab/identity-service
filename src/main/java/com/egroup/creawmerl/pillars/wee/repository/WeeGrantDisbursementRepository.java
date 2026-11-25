package com.egroup.creawmerl.pillars.wee.repository;

import com.egroup.creawmerl.pillars.wee.model.WeeGrantDisbursement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface WeeGrantDisbursementRepository extends JpaRepository<WeeGrantDisbursement, Integer> {

    Optional<WeeGrantDisbursement> findByIdAndDeletedFalse(Integer id);

    List<WeeGrantDisbursement> findByGrantIdAndDeletedFalseOrderByIdAsc(Integer grantId);

    boolean existsByGrantIdAndDeletedFalse(Integer grantId);

    /** The total paid on an award; zero when nothing is. */
    @Query("select coalesce(sum(payment.amount), 0) from WeeGrantDisbursement payment where payment.grantId = :grantId and payment.deleted = false")
    BigDecimal sumPaid(@Param("grantId") Integer grantId);
}

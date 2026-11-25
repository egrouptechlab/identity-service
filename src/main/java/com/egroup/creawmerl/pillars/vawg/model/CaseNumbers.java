package com.egroup.creawmerl.pillars.vawg.model;

import lombok.experimental.UtilityClass;

/** The case numbers shown for VAWG cases, made from their ids: {@code CRW-VAWG-0001} and {@code CRW-MED-0003}. */
@UtilityClass
public class CaseNumbers {

    public String legalCase(final Integer legalCaseId) {
        return legalCaseId == null ? null : "CRW-VAWG-%04d".formatted(legalCaseId);
    }

    public String mediationCase(final Integer mediationCaseId) {
        return mediationCaseId == null ? null : "CRW-MED-%04d".formatted(mediationCaseId);
    }
}

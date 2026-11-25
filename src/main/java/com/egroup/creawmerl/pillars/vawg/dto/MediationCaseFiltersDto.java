package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.pillars.vawg.model.MediationStatus;
import lombok.Getter;
import lombok.Setter;

/** The filters of the mediation list: a VAWG record list's, plus {@code mediationStatus} ({@code OPEN} or an outcome). */
@Getter
@Setter
public class MediationCaseFiltersDto extends VawgRecordFiltersDto {

    private MediationStatus mediationStatus;
}

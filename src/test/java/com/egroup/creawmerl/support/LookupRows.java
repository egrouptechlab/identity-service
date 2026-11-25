package com.egroup.creawmerl.support;

import com.egroup.creawmerl.platform.location.model.County;
import com.egroup.creawmerl.platform.location.model.SubCounty;
import com.egroup.creawmerl.platform.location.model.Ward;
import com.egroup.creawmerl.platform.people.model.PartnerInstitution;
import com.egroup.creawmerl.platform.pillar.model.Pillar;
import com.egroup.creawmerl.platform.programmes.model.ActivityTopic;
import com.egroup.creawmerl.platform.programmes.model.ActivityType;
import com.egroup.creawmerl.platform.projects.model.Donor;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import com.egroup.creawmerl.shared.model.BaseEntity;
import com.egroup.creawmerl.shared.model.RecordStatus;

/** Lookup rows as repositories would return them, for service tests. */
public final class LookupRows {

    private LookupRows() {
    }

    public static Pillar pillar(final int id, final String code) {
        Pillar pillar = withId(new Pillar(), id);
        pillar.setCode(code);
        pillar.setName(code + " pillar");
        return pillar;
    }

    public static County county(final int id, final String name) {
        County county = withId(new County(), id);
        county.setName(name);
        return county;
    }

    public static SubCounty subCounty(final int id, final int countyId, final String name) {
        SubCounty subCounty = withId(new SubCounty(), id);
        subCounty.setCountyId(countyId);
        subCounty.setName(name);
        return subCounty;
    }

    public static Ward ward(final int id, final int subCountyId, final String name) {
        Ward ward = withId(new Ward(), id);
        ward.setSubCountyId(subCountyId);
        ward.setName(name);
        return ward;
    }

    public static Donor donor(final int id, final String name) {
        Donor donor = withId(new Donor(), id);
        donor.setName(name);
        return donor;
    }

    public static PartnerInstitution institution(final int id, final Integer countyId, final String name) {
        PartnerInstitution institution = withId(new PartnerInstitution(), id);
        institution.setCountyId(countyId);
        institution.setName(name);
        institution.setInstitutionType("COURT");
        institution.setContactDetails("0711000000");
        return institution;
    }

    public static ActivityType activityType(final int id, final int pillarId, final String code, final String name) {
        ActivityType activityType = withId(new ActivityType(), id);
        activityType.setPillarId(pillarId);
        activityType.setCode(code);
        activityType.setName(name);
        return activityType;
    }

    public static ActivityTopic topic(final int id, final int activityTypeId, final String code, final String name, final int sequenceNo) {
        ActivityTopic topic = withId(new ActivityTopic(), id);
        topic.setActivityTypeId(activityTypeId);
        topic.setCode(code);
        topic.setName(name);
        topic.setSequenceNo(sequenceNo);
        return topic;
    }

    /** List filters with every parameter left out. */
    public static LookupFiltersDto filters() {
        return new LookupFiltersDto(null, null, null, null, null, null, null, null, null);
    }

    /** {@code row} with its status set to {@code INACTIVE}. */
    public static <T extends BaseEntity> T retired(final T row) {
        row.setStatus(RecordStatus.INACTIVE.name());
        return row;
    }

    private static <T extends BaseEntity> T withId(final T row, final int id) {
        row.setId(id);
        return row;
    }
}

package com.egroup.creawmerl.platform.referrals.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.Map;

/** The names a page of referrals shows, each by id; {@code participantIds} gives each referral's participant by enrolment id. */
@Getter
@Builder
public class ReferralNamesDto {

    private final Map<Integer, Integer> participantIds;
    private final Map<Integer, String> participantNames;
    private final Map<Integer, String> pillarNames;
    private final Map<Integer, String> stageNames;
    private final Map<Integer, String> projectNames;
    private final Map<Integer, String> institutionNames;
    private final Map<Integer, String> userNames;
}

package com.egroup.creawmerl.pillars.wee.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * When the next BDS visit is due ({@code wee_bds_visits.next_follow_up}), served as
 * {@code FOLLOW_UP_INTERVAL}; the server works out {@code next_follow_up_date} from it.
 */
@Getter
@RequiredArgsConstructor
public enum FollowUpInterval {
    WEEKS_2("2 weeks", 14),
    WEEKS_4("4 weeks", 28),
    WEEKS_8("8 weeks", 56);

    /** The name shown in {@code /references}. */
    private final String label;
    /** Days from the visit to the next one. */
    private final int days;
}

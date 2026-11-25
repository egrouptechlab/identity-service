package com.egroup.creawmerl.pillars.wee.model;

/**
 * Where a WEE graduation stands ({@code wee_graduations.graduation_status}): a BDS visit recommends it,
 * the pillar lead approves or rejects it, and the app records it as graduated.
 */
public enum GraduationStatus {
    RECOMMENDED, APPROVED, REJECTED, GRADUATED
}

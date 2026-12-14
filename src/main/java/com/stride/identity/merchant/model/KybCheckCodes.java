package com.stride.identity.merchant.model;

import java.util.Set;
import lombok.experimental.UtilityClass;

/** How a KYB check is recorded, and the results a check can have. */
@UtilityClass
public class KybCheckCodes {

    /** A back-office user records the result by hand; also stored as the check's provider. */
    public static final String MANUAL = "MANUAL";
    /** The configured provider runs the check. */
    public static final String RUN = "RUN";

    public static final String PASS = "PASS";
    public static final String FAIL = "FAIL";
    public static final String REVIEW = "REVIEW";
    public static final String ERROR = "ERROR";
    public static final Set<String> RESULTS = Set.of(PASS, FAIL, REVIEW, ERROR);

}

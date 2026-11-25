package com.stride.onboarding.shared.validation;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * Checks an IP range in CIDR notation, such as {@code 196.201.214.0/24} or {@code 2001:db8::/32}.
 * Only numeric addresses are accepted: a host name would trigger a DNS lookup.
 */
public final class CidrValidator {

    private static final int IPV4_MAX_PREFIX = 32;
    private static final int IPV6_MAX_PREFIX = 128;
    private static final int IPV6_ADDRESS_BYTES = 16;
    private static final int IPV4_OCTETS = 4;
    private static final int MAX_OCTET = 255;

    private CidrValidator() {
    }

    public static boolean isValid(final String cidr) {
        if (cidr == null) {
            return false;
        }
        String[] addressAndPrefix = cidr.split("/", -1);
        if (addressAndPrefix.length != 2 || addressAndPrefix[0].contains("%")) {
            return false;
        }
        Integer prefix = parseNumber(addressAndPrefix[1]);
        if (prefix == null) {
            return false;
        }
        String address = addressAndPrefix[0];
        return address.contains(":") ? isValidIpv6(address, prefix) : isValidIpv4(address, prefix);
    }

    private static boolean isValidIpv4(final String address, final int prefix) {
        String[] octets = address.split("\\.", -1);
        if (octets.length != IPV4_OCTETS || prefix < 0 || prefix > IPV4_MAX_PREFIX) {
            return false;
        }
        for (String octet : octets) {
            Integer value = parseNumber(octet);
            if (value == null || value < 0 || value > MAX_OCTET) {
                return false;
            }
        }
        return true;
    }

    /** {@link InetAddress#getByName} does no DNS lookup here: the text contains ':' so it is a literal. */
    private static boolean isValidIpv6(final String address, final int prefix) {
        try {
            return InetAddress.getByName(address).getAddress().length == IPV6_ADDRESS_BYTES
                    && prefix >= 0 && prefix <= IPV6_MAX_PREFIX;
        } catch (UnknownHostException | SecurityException e) {
            return false;
        }
    }

    private static Integer parseNumber(final String text) {
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

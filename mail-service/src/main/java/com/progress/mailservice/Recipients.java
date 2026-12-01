package com.progress.mailservice;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Address checks and log-safe formatting. */
public final class Recipients {

    private static final Pattern ADDRESS = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s.]+$");

    /**
     * Reserved names (RFC 2606, RFC 6761, ICANN's ".internal") that can never receive mail, such as the
     * seed account's progress@lunchledger.local. Sending to them only bounces, and bounces hurt the
     * sending domain's reputation.
     */
    private static final Set<String> RESERVED_TLDS = Set.of("local", "localhost", "test", "example", "invalid", "internal");
    private static final Set<String> RESERVED_DOMAINS = Set.of("example.com", "example.net", "example.org");

    private Recipients() {
    }

    public static boolean isValid(String address) {
        return address != null && address.length() <= 254 && ADDRESS.matcher(address).matches();
    }

    /** Only meaningful for an address that {@link #isValid passes}. */
    public static boolean isUndeliverable(String address) {
        String domain = domain(address);
        String tld = domain.substring(domain.lastIndexOf('.') + 1);
        return RESERVED_TLDS.contains(tld) || RESERVED_DOMAINS.stream()
                .anyMatch(d -> domain.equals(d) || domain.endsWith("." + d));
    }

    /** "ram.thapa@gmail.com" becomes "r***@gmail.com": enough to tell emails apart in logs. */
    public static String mask(String address) {
        if (address == null || address.indexOf('@') < 1) {
            return "***";
        }
        return address.charAt(0) + "***@" + domain(address);
    }

    private static String domain(String address) {
        return address.substring(address.lastIndexOf('@') + 1).toLowerCase(Locale.ROOT);
    }
}

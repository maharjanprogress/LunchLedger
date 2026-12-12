package com.progress.lunchledger.gmail.parse;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The bare address in a From header: {@code "Bank Alerts" <alerts@bank.com>} gives {@code alerts@bank.com}. */
public final class SenderAddress {

    private static final Pattern ANGLE = Pattern.compile("<\\s*([^<>\\s@]+@[^<>\\s@]+)\\s*>");
    private static final Pattern BARE = Pattern.compile("^\\s*([^<>\\s@\"]+@[^<>\\s@\"]+)\\s*$");

    private SenderAddress() {
    }

    public static Optional<String> parse(String fromHeader) {
        if (fromHeader == null) {
            return Optional.empty();
        }
        Matcher m = ANGLE.matcher(fromHeader);
        String addr = null;
        if (m.find()) {
            addr = m.group(1);
            if (m.find()) {
                return Optional.empty(); // several addresses: not a single, clear sender
            }
        } else {
            Matcher b = BARE.matcher(fromHeader);
            if (b.matches()) {
                addr = b.group(1);
            }
        }
        return Optional.ofNullable(addr).map(a -> a.toLowerCase(Locale.ROOT));
    }

    public static String domain(String address) {
        int at = address.lastIndexOf('@');
        return at < 0 ? "" : address.substring(at + 1).toLowerCase(Locale.ROOT);
    }
}

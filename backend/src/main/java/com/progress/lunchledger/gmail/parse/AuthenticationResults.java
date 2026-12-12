package com.progress.lunchledger.gmail.parse;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Decides whether an email really comes from the domain in its From address, using the
 * {@code Authentication-Results} header Gmail adds when it receives the message.
 *
 * <p>Only the topmost such header counts: receiving servers add theirs above everything already in the
 * message, so lower ones may have been written by the sender, forgery included. It must be Gmail's
 * ({@code mx.google.com}) and report either DMARC {@code pass} for the From domain, or a DKIM
 * {@code pass} whose signing domain is the From domain or a parent of it. SPF alone is not enough: it
 * checks the envelope sender, which can differ from the From address people see.
 */
public final class AuthenticationResults {

    static final String GMAIL_AUTHSERV_ID = "mx.google.com";

    private static final Pattern DMARC = Pattern.compile("(?i)\\bdmarc\\s*=\\s*pass\\b[^;]*?\\bheader\\.from\\s*=\\s*\"?([a-z0-9.-]+)");
    private static final Pattern DKIM = Pattern.compile("(?i)\\bdkim\\s*=\\s*pass\\b[^;]*?\\bheader\\.(?:i\\s*=\\s*\"?[^@\\s;]*@|d\\s*=\\s*\"?)([a-z0-9.-]+)");

    private AuthenticationResults() {
    }

    public static boolean verifies(List<MessageHeader> headers, String fromDomain) {
        if (headers == null || fromDomain == null || fromDomain.isBlank()) {
            return false;
        }
        String domain = fromDomain.toLowerCase(Locale.ROOT);
        String top = headers.stream()
                .filter(h -> "Authentication-Results".equalsIgnoreCase(h.name()))
                .map(MessageHeader::value)
                .findFirst()
                .orElse(null);
        if (top == null) {
            return false;
        }
        String value = top.replaceAll("\\s+", " ").trim();
        int semi = value.indexOf(';');
        String authserv = (semi < 0 ? value : value.substring(0, semi)).trim().toLowerCase(Locale.ROOT);
        if (!authserv.equals(GMAIL_AUTHSERV_ID)) {
            return false;
        }
        // DMARC already enforces alignment with the From domain.
        Matcher dmarc = DMARC.matcher(value);
        while (dmarc.find()) {
            if (dmarc.group(1).toLowerCase(Locale.ROOT).equals(domain)) {
                return true;
            }
        }
        Matcher dkim = DKIM.matcher(value);
        while (dkim.find()) {
            String signer = dkim.group(1).toLowerCase(Locale.ROOT);
            if (aligned(domain, signer)) {
                return true;
            }
        }
        return false;
    }

    /** Relaxed alignment: the signer is the From domain or a parent domain (never a bare public suffix). */
    static boolean aligned(String fromDomain, String signer) {
        if (signer.isEmpty() || !signer.contains(".")) {
            return false;
        }
        return fromDomain.equals(signer) || fromDomain.endsWith("." + signer);
    }
}

package com.progress.lunchledger.gmail.parse;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads a bank or wallet alert's text: which way the money went, the transaction amount and currency,
 * and any username written after one of the owner's keywords (e.g. "lunchledger ram").
 *
 * <p>Two common shapes are understood, and both may appear in one email:
 * <ul>
 *   <li>labelled fields, one per line or table row: {@code Transaction Type: CREDIT},
 *       {@code Transaction Currency: NPR}, {@code Transaction Amount: 120.00};</li>
 *   <li>sentences: {@code Your a/c ... has been Credited by NPR 4,500.00 on ...}.</li>
 * </ul>
 * Balance figures ({@code Current Balance}, {@code Available Balance ... is NPR ...}) are never taken as
 * the amount. The parser only reports what it found; {@code AlertEvaluator} decides whether that is
 * clear enough to record a payment.
 */
public final class AlertParser {

    public enum Direction {CREDIT, DEBIT, UNKNOWN, CONFLICTING}

    /**
     * @param direction    which way the money went, from type fields and credit/debit wording
     * @param currencies   currency codes seen with the transaction (Rs. and रु count as NPR)
     * @param amounts      distinct transaction amounts found (balances excluded), 2 decimals where possible
     * @param usernames    distinct words found right after a keyword, lower-cased
     * @param keywordFound whether any keyword appeared at all, even without a usable username after it
     */
    public record ParsedAlert(Direction direction, Set<String> currencies, Set<BigDecimal> amounts,
                              Set<String> usernames, boolean keywordFound) {
    }

    private static final String CURRENCY = "(NPR|INR|USD|EUR|GBP|AUD|Rs\\.?|रु\\.?)";
    private static final String NUMBER = "([0-9][0-9,]*(?:\\.[0-9]+)?)";

    /** "Label: value" or "Label<TAB>value" on one line. Labels are short and contain no digits-with-commas. */
    private static final Pattern FIELD = Pattern.compile(
            "^[ \\t]*([A-Za-z][A-Za-z .()/&'-]{0,40}?)[ \\t]*(?::|\\t)[ \\t]*(\\S.*?)[ \\t]*$", Pattern.MULTILINE);

    private static final Pattern TYPE_LABEL = Pattern.compile(
            "^(?:transaction|txn|tran|trans)?\\s*(?:type|nature)$|^(?:dr\\s*/\\s*cr|cr\\s*/\\s*dr|dr\\s*cr|cr\\s*dr)$");
    private static final Pattern AMOUNT_LABEL = Pattern.compile("\\b(?:amount|amt)\\b");
    private static final Pattern NOT_THE_AMOUNT_LABEL = Pattern.compile(
            "\\b(?:balance|bal|charges?|fees?|commission|limit|due|minimum|min|outstanding|interest|tax|vat|available)\\b");
    private static final Pattern FIELD_AMOUNT = Pattern.compile(
            "^(?:" + CURRENCY + "\\s*)?" + NUMBER + "(?:\\s*(NPR|INR|USD|EUR|GBP|AUD)\\b)?", Pattern.CASE_INSENSITIVE);

    private static final String VERB = "(credited|debited|deposited|withdrawn|received|sent)";
    /** "Credited by NPR 4,500.00", "received Rs. 500", "debited with an amount of NPR 1,000" */
    private static final Pattern VERB_THEN_AMOUNT = Pattern.compile(
            "\\b" + VERB + "\\s*(?:by|with|for|of|from|in)?\\s*(?:an?\\s+amount\\s+of\\s*)?(?<![\\p{L}])" + CURRENCY + "\\s*" + NUMBER,
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    /** "NPR 500.00 has been credited", "Rs 250 received" */
    private static final Pattern AMOUNT_THEN_VERB = Pattern.compile(
            "(?<![\\p{L}])" + CURRENCY + "\\s*" + NUMBER + "\\s+(?:has\\s+been\\s+|have\\s+been\\s+|was\\s+|is\\s+|been\\s+)?" + VERB + "\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Pattern USERNAME_TAIL = Pattern.compile("[._-]+$");

    private AlertParser() {
    }

    public static ParsedAlert parse(String rawText, Collection<String> keywords) {
        String text = normalize(rawText);
        Set<Direction> directions = new LinkedHashSet<>();
        Set<String> currencies = new LinkedHashSet<>();
        Set<BigDecimal> amounts = new LinkedHashSet<>();

        readFields(text, directions, currencies, amounts);
        readSentences(text, directions, currencies, amounts);

        Direction direction = directions.isEmpty() ? Direction.UNKNOWN
                : directions.size() > 1 ? Direction.CONFLICTING : directions.iterator().next();

        Set<String> usernames = new LinkedHashSet<>();
        boolean keywordFound = readUsernames(text, keywords, usernames);
        return new ParsedAlert(direction, currencies, amounts, usernames, keywordFound);
    }

    private static void readFields(String text, Set<Direction> directions, Set<String> currencies, Set<BigDecimal> amounts) {
        Matcher m = FIELD.matcher(text);
        while (m.find()) {
            String label = m.group(1).toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
            String value = m.group(2).trim();
            if (TYPE_LABEL.matcher(label).find()) {
                Direction d = directionWord(value);
                if (d != null) {
                    directions.add(d);
                }
            } else if (label.contains("currency") || label.equals("ccy")) {
                String code = currencyCode(value.split("\\s+")[0]);
                if (code != null) {
                    currencies.add(code);
                }
            } else if (AMOUNT_LABEL.matcher(label).find() && !NOT_THE_AMOUNT_LABEL.matcher(label).find()) {
                Matcher a = FIELD_AMOUNT.matcher(value);
                if (a.find()) {
                    BigDecimal amount = number(a.group(2));
                    if (amount != null) {
                        amounts.add(amount);
                    }
                    String code = currencyCode(a.group(1) != null ? a.group(1) : a.group(3));
                    if (code != null) {
                        currencies.add(code);
                    }
                }
            }
        }
    }

    private static void readSentences(String text, Set<Direction> directions, Set<String> currencies, Set<BigDecimal> amounts) {
        for (Pattern p : new Pattern[]{VERB_THEN_AMOUNT, AMOUNT_THEN_VERB}) {
            Matcher m = p.matcher(text);
            boolean verbFirst = p == VERB_THEN_AMOUNT;
            while (m.find()) {
                String verb = verbFirst ? m.group(1) : m.group(3);
                String cur = verbFirst ? m.group(2) : m.group(1);
                String num = verbFirst ? m.group(3) : m.group(2);
                Direction d = directionWord(verb);
                BigDecimal amount = number(num);
                if (d == null || amount == null) {
                    continue;
                }
                directions.add(d);
                amounts.add(amount);
                String code = currencyCode(cur);
                if (code != null) {
                    currencies.add(code);
                }
            }
        }
    }

    /**
     * True if any keyword appeared; every word right after one, on the same line, is added to {@code out}.
     * Remarks are one field on one line, so the next line (usually another label) is never taken as a name.
     */
    private static boolean readUsernames(String text, Collection<String> keywords, Set<String> out) {
        boolean found = false;
        if (keywords == null) {
            return false;
        }
        for (String keyword : keywords) {
            if (keyword == null || keyword.isBlank()) {
                continue;
            }
            String k = Pattern.quote(keyword.trim());
            Pattern any = Pattern.compile("(?<![\\p{L}\\p{N}])" + k + "(?![\\p{L}\\p{N}])",
                    Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
            if (any.matcher(text).find()) {
                found = true;
            }
            Pattern withName = Pattern.compile(
                    "(?<![\\p{L}\\p{N}])" + k + "[ \\t:,;_+/\\-]+([A-Za-z0-9._-]{3,40})(?![A-Za-z0-9._-])",
                    Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
            Matcher m = withName.matcher(text);
            while (m.find()) {
                String name = USERNAME_TAIL.matcher(m.group(1)).replaceAll("");
                if (name.length() >= 3) {
                    out.add(name.toLowerCase(Locale.ROOT));
                }
            }
        }
        return found;
    }

    static String normalize(String s) {
        if (s == null) {
            return "";
        }
        return s.replace(' ', ' ').replace(' ', ' ').replace(' ', ' ')
                .replaceAll("[​-‍﻿]", "")
                .replace("\r\n", "\n").replace('\r', '\n');
    }

    private static Direction directionWord(String raw) {
        String w = raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", " ").trim().split("\\s+")[0];
        return switch (w) {
            case "credit", "credited", "cr", "deposit", "deposited", "received" -> Direction.CREDIT;
            case "debit", "debited", "dr", "withdrawal", "withdraw", "withdrawn", "sent" -> Direction.DEBIT;
            default -> null;
        };
    }

    private static String currencyCode(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String c = raw.trim().replaceAll("[.:]+$", "");
        if (c.equalsIgnoreCase("rs") || c.equals("रु")) {
            return "NPR";
        }
        return c.matches("(?i)[a-z]{3}") ? c.toUpperCase(Locale.ROOT) : null;
    }

    /** "4,500.00" → 4500.00; at least 2 decimals so equal amounts compare equal. Null if unreadable. */
    static BigDecimal number(String raw) {
        if (raw == null) {
            return null;
        }
        String digits = raw.replace(",", "");
        if (digits.endsWith(".")) {
            digits = digits.substring(0, digits.length() - 1);
        }
        try {
            BigDecimal n = new BigDecimal(digits).stripTrailingZeros();
            return n.scale() < 2 ? n.setScale(2) : n;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

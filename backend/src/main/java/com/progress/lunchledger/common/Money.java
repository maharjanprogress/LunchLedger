package com.progress.lunchledger.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** All amounts are NPR with 2 decimal places. */
public final class Money {

    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private Money() {
    }

    public static BigDecimal of(BigDecimal value) {
        return value == null ? ZERO : value.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal nz(BigDecimal value) {
        return value == null ? ZERO : value;
    }

    /** "Rs. 1,00,000.00": South Asian digit grouping, like the app shows amounts. */
    public static String text(BigDecimal value) {
        BigDecimal v = of(value);
        String plain = v.abs().toPlainString();
        int dot = plain.indexOf('.');
        String whole = plain.substring(0, dot);
        if (whole.length() > 3) {
            String head = whole.substring(0, whole.length() - 3);
            StringBuilder grouped = new StringBuilder();
            for (int i = 0; i < head.length(); i++) {
                if (i > 0 && (head.length() - i) % 2 == 0) {
                    grouped.append(',');
                }
                grouped.append(head.charAt(i));
            }
            whole = grouped + "," + whole.substring(whole.length() - 3);
        }
        return (v.signum() < 0 ? "-" : "") + "Rs. " + whole + plain.substring(dot);
    }
}

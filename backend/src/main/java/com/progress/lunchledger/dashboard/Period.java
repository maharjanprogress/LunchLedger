package com.progress.lunchledger.dashboard;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;

/** Report granularity. Weeks start on Sunday (Nepal's working week). */
public enum Period {
    DAILY, WEEKLY, MONTHLY;

    public static final DayOfWeek WEEK_START = DayOfWeek.SUNDAY;

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    public LocalDate startOf(LocalDate d) {
        return switch (this) {
            case DAILY -> d;
            case WEEKLY -> d.with(TemporalAdjusters.previousOrSame(WEEK_START));
            case MONTHLY -> d.withDayOfMonth(1);
        };
    }

    public LocalDate next(LocalDate start) {
        return switch (this) {
            case DAILY -> start.plusDays(1);
            case WEEKLY -> start.plusWeeks(1);
            case MONTHLY -> start.plusMonths(1);
        };
    }

    public LocalDate endOf(LocalDate start) {
        return next(start).minusDays(1);
    }

    public String label(LocalDate start) {
        return switch (this) {
            case DAILY -> DAY.format(start);
            case WEEKLY -> "Week of " + DAY.format(start);
            case MONTHLY -> MONTH.format(start);
        };
    }

    /** Default window: last 14 days, 12 weeks or 12 months, ending with the current bucket. */
    public LocalDate defaultFrom(LocalDate today) {
        return switch (this) {
            case DAILY -> today.minusDays(13);
            case WEEKLY -> startOf(today).minusWeeks(11);
            case MONTHLY -> startOf(today).minusMonths(11);
        };
    }
}

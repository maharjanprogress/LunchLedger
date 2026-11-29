package com.progress.lunchledger.dashboard;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class PeriodTest {

    @Test
    void weeksStartOnSunday() {
        LocalDate wednesday = LocalDate.of(2026, 11, 25);
        LocalDate start = Period.WEEKLY.startOf(wednesday);
        assertThat(start).isEqualTo(LocalDate.of(2026, 11, 22));
        assertThat(start.getDayOfWeek()).isEqualTo(DayOfWeek.SUNDAY);
        assertThat(Period.WEEKLY.endOf(start)).isEqualTo(LocalDate.of(2026, 11, 28));
    }

    @Test
    void sundayIsItsOwnWeekStart() {
        LocalDate sunday = LocalDate.of(2026, 11, 29);
        assertThat(Period.WEEKLY.startOf(sunday)).isEqualTo(sunday);
    }

    @Test
    void monthBuckets() {
        LocalDate d = LocalDate.of(2026, 2, 17);
        assertThat(Period.MONTHLY.startOf(d)).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(Period.MONTHLY.endOf(LocalDate.of(2026, 2, 1))).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(Period.MONTHLY.label(LocalDate.of(2026, 2, 1))).isEqualTo("Feb 2026");
    }

    @Test
    void defaultWindows() {
        LocalDate today = LocalDate.of(2026, 11, 29);
        assertThat(Period.DAILY.defaultFrom(today)).isEqualTo(LocalDate.of(2026, 11, 16));
        assertThat(Period.WEEKLY.defaultFrom(today)).isEqualTo(LocalDate.of(2026, 9, 13));
        assertThat(Period.MONTHLY.defaultFrom(today)).isEqualTo(LocalDate.of(2025, 12, 1));
    }
}

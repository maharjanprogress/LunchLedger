package com.progress.lunchledger.dashboard;

import com.progress.lunchledger.dashboard.DashboardDtos.Dashboard;
import com.progress.lunchledger.dashboard.DashboardDtos.Report;
import com.progress.lunchledger.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService service;
    private final CurrentUser me;

    @GetMapping("/api/dashboard")
    public Dashboard dashboard() {
        return service.dashboard(me.id());
    }

    /** Expense summary grouped by day, week (Sunday start) or month. */
    @GetMapping("/api/reports/expenses")
    public Report expenses(
            @RequestParam(defaultValue = "DAILY") Period period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.report(me.id(), period, from, to);
    }
}

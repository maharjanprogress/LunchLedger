package com.progress.lunchledger.tab;

import com.progress.lunchledger.gmail.GmailDtos.PayerCheckResponse;
import com.progress.lunchledger.security.CurrentUser;
import com.progress.lunchledger.tab.TabDtos.TabDetail;
import com.progress.lunchledger.tab.TabDtos.TabsResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tabs")
@RequiredArgsConstructor
public class TabController {

    private final TabService service;
    private final CurrentUser me;

    @GetMapping
    public TabsResponse list() {
        return service.list(me.id());
    }

    @GetMapping("/{tabId}")
    public TabDetail get(@PathVariable Long tabId) {
        return service.get(me.id(), tabId);
    }

    /** "I've just paid": checks the owner's Gmail now, if they have automatic checks on. */
    @PostMapping("/{tabId}/check-payment")
    public PayerCheckResponse checkPayment(@PathVariable Long tabId) {
        return service.checkPayment(me.id(), tabId);
    }
}

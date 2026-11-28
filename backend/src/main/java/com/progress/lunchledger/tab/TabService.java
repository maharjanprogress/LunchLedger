package com.progress.lunchledger.tab;

import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.common.Money;
import com.progress.lunchledger.ledger.LedgerDtos.Ledger;
import com.progress.lunchledger.ledger.LedgerDtos.Totals;
import com.progress.lunchledger.ledger.LedgerService;
import com.progress.lunchledger.tab.TabDtos.TabDetail;
import com.progress.lunchledger.tab.TabDtos.TabSummary;
import com.progress.lunchledger.tab.TabDtos.TabsResponse;
import com.progress.lunchledger.user.UserSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Read-only view for a user of the colleague entries other users have linked to them. */
@Service
@RequiredArgsConstructor
public class TabService {

    private final ColleagueRepository colleagues;
    private final LedgerService ledger;

    @Transactional(readOnly = true)
    public TabsResponse list(Long me) {
        List<Colleague> linked = colleagues.findLinkedTo(me);
        Map<Long, Totals> totals = ledger.totalsFor(linked);
        List<TabSummary> tabs = linked.stream()
                .map(c -> new TabSummary(c.getId(), UserSummary.of(c.getOwner()), c.getName(), totals.get(c.getId())))
                .toList();
        BigDecimal owed = tabs.stream().map(t -> t.totals().balance().max(BigDecimal.ZERO))
                .reduce(Money.ZERO, BigDecimal::add);
        return new TabsResponse(owed, tabs);
    }

    @Transactional(readOnly = true)
    public TabDetail get(Long me, Long tabId) {
        Colleague c = colleagues.findLinkedToById(tabId, me).orElseThrow(() -> ApiException.notFound("Tab"));
        Ledger l = ledger.ledger(c);
        return new TabDetail(new TabSummary(c.getId(), UserSummary.of(c.getOwner()), c.getName(), l.totals()), l);
    }
}

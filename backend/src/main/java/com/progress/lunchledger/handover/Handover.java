package com.progress.lunchledger.handover;

import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.common.Auditable;
import com.progress.lunchledger.lunch.Lunch;
import com.progress.lunchledger.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Part of one colleague's balance moved onto other colleagues (or "Me") on a given day. On the giver's
 * ledger the total acts like a payment; each {@link HandoverPart} is a charge on the taker's ledger.
 * <p>
 * A handover made while recording a lunch has {@link #lunch} set: it moves part of the giver's share of
 * that lunch (the giver may then be "Me"), its credit pays off that share first, and only the lunch
 * editor changes it.
 */
@Getter
@Setter
@Entity
@Table(name = "handovers")
public class Handover extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id")
    private User owner;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "from_colleague_id")
    private Colleague fromColleague;

    /** Set when this handover was made on a lunch; null for one made from a colleague's tab. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lunch_id")
    private Lunch lunch;

    @Column(name = "handed_on", nullable = false)
    private LocalDate handedOn;

    @Column(length = 500)
    private String note;

    @OneToMany(mappedBy = "handover", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<HandoverPart> parts = new ArrayList<>();

    public BigDecimal total() {
        return parts.stream().map(HandoverPart::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}

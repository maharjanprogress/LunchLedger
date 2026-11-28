package com.progress.lunchledger.colleague;

import com.progress.lunchledger.common.Auditable;
import com.progress.lunchledger.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Someone the owner buys lunch for. Every owner also has exactly one {@code self} entry ("Me")
 * so their own food counts toward totals without ever being owed.
 */
@Getter
@Setter
@Entity
@Table(name = "colleagues")
public class Colleague extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id")
    private User owner;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 1000)
    private String notes;

    @Column(nullable = false)
    private boolean regular;

    @Column(name = "is_self", nullable = false)
    private boolean self;

    @Column(nullable = false)
    private boolean archived;

    /** The real LunchLedger account (an accepted friend) this entry is tagged to, if any. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "linked_user_id")
    private User linkedUser;

    public static Colleague selfFor(User owner) {
        Colleague c = new Colleague();
        c.setOwner(owner);
        c.setName("Me");
        c.setSelf(true);
        c.setRegular(true);
        return c;
    }
}

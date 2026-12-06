package com.progress.lunchledger.lunch;

import com.progress.lunchledger.common.Auditable;
import com.progress.lunchledger.handover.Handover;
import com.progress.lunchledger.restaurant.Restaurant;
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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Entity
@Table(name = "lunches")
public class Lunch extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id")
    private User owner;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "restaurant_id")
    private Restaurant restaurant;

    @Column(name = "lunch_date", nullable = false)
    private LocalDate lunchDate;

    @Column(length = 500)
    private String note;

    @OneToMany(mappedBy = "lunch", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<LunchItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "lunch", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LunchShare> shares = new ArrayList<>();

    /** Parts of people's shares on this lunch that others took over; at most one per giver. */
    @OneToMany(mappedBy = "lunch", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Handover> handovers = new ArrayList<>();
}

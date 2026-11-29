package com.progress.lunchledger.lunch;

import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.restaurant.FoodItem;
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

import java.math.BigDecimal;

/** One thing one participant had. Name and price are a snapshot, so menu changes never rewrite history. */
@Getter
@Setter
@Entity
@Table(name = "lunch_items")
public class LunchItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lunch_id")
    private Lunch lunch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "colleague_id")
    private Colleague colleague;

    /** Null for custom one-off items, or if the menu item was later deleted. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "food_item_id")
    private FoodItem foodItem;

    @Column(name = "item_name", nullable = false, length = 120)
    private String itemName;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "line_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal lineTotal;
}

package com.progress.lunchledger.gmail;

import com.progress.lunchledger.common.Auditable;
import com.progress.lunchledger.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A user's Gmail grant and monitoring settings. Sync bookkeeping (lease, cursor, last run) is written
 * with targeted SQL by {@link GmailLeases}; {@link DynamicUpdate} makes settings saves write only the
 * columns they change, so the two never overwrite each other.
 */
@Getter
@Setter
@Entity
@DynamicUpdate
@Table(name = "gmail_connections")
public class GmailConnection extends Auditable {

    public static final int DEFAULT_INTERVAL_MINUTES = 15;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GmailStatus status = GmailStatus.DISCONNECTED;

    @Column(name = "gmail_address")
    private String gmailAddress;

    @Column(name = "refresh_token_enc")
    private String refreshTokenEnc;

    @Column(name = "connected_at")
    private Instant connectedAt;

    @Column(name = "interval_minutes", nullable = false)
    private int intervalMinutes = DEFAULT_INTERVAL_MINUTES;

    @Column(name = "monitoring_since")
    private Instant monitoringSince;

    @Column(name = "sync_cursor")
    private Instant syncCursor;

    @Column(name = "next_sync_at")
    private Instant nextSyncAt;

    @Column(name = "last_sync_at")
    private Instant lastSyncAt;

    @Column(name = "last_success_at")
    private Instant lastSuccessAt;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "failure_count", nullable = false)
    private int failureCount;

    @Column(name = "last_run_credited")
    private Integer lastRunCredited;

    @Column(name = "last_run_review")
    private Integer lastRunReview;

    @Column(name = "last_manual_sync_at")
    private Instant lastManualSyncAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "gmail_keywords", joinColumns = @JoinColumn(name = "connection_id"))
    @Column(name = "keyword", nullable = false, length = 20)
    @OrderBy("keyword")
    private Set<String> keywords = new LinkedHashSet<>();

    @OneToMany(mappedBy = "connection", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<GmailSender> senders = new ArrayList<>();

    public boolean isMonitoring() {
        return status == GmailStatus.ACTIVE && monitoringSince != null && !senders.isEmpty();
    }
}

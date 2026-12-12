package com.progress.lunchledger.support;

import com.progress.lunchledger.auth.AccountService;
import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.friend.Friendship;
import com.progress.lunchledger.friend.FriendshipRepository;
import com.progress.lunchledger.friend.FriendshipStatus;
import com.progress.lunchledger.gmail.GmailConnection;
import com.progress.lunchledger.gmail.GmailConnectionRepository;
import com.progress.lunchledger.gmail.GmailSender;
import com.progress.lunchledger.gmail.GmailStatus;
import com.progress.lunchledger.gmail.TokenCipher;
import com.progress.lunchledger.gmail.api.FetchedMessage;
import com.progress.lunchledger.gmail.api.GmailApi;
import com.progress.lunchledger.gmail.parse.MessageHeader;
import com.progress.lunchledger.payment.PaymentMethod;
import com.progress.lunchledger.security.JwtService;
import com.progress.lunchledger.user.User;
import com.progress.lunchledger.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Spring Boot against a real Postgres (Testcontainers; needs Docker). One container and one application
 * context are shared by every subclass. Google is never called: {@link GmailApi} is a mock.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=integration-test-secret",
        "app.frontend-url=https://lunch.example.test",
        "app.mail.enabled=false",
        "app.seed.username=",
        "app.oauth.google.client-id=test-client.apps.googleusercontent.com",
        "app.oauth.google.client-secret=test-secret",
        "app.gmail.token-key=integration-test-gmail-key",
        "app.gmail.scheduler-enabled=false",
        "app.gmail.max-auto-amount=100000",
})
@AutoConfigureMockMvc
public abstract class PostgresIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");
    protected static final Path UPLOADS;

    static {
        POSTGRES.start();
        try {
            UPLOADS = Files.createTempDirectory("lunchledger-uploads");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @DynamicPropertySource
    static void uploads(DynamicPropertyRegistry registry) {
        registry.add("app.uploads.dir", UPLOADS::toString);
    }

    private static final AtomicInteger SEQ = new AtomicInteger();

    public static final String BANK = "txn@bank.example.np";

    @MockitoBean
    protected GmailApi gmailApi;

    @Autowired
    protected AccountService accounts;
    @Autowired
    protected UserRepository users;
    @Autowired
    protected FriendshipRepository friendships;
    @Autowired
    protected ColleagueRepository colleagues;
    @Autowired
    protected GmailConnectionRepository connections;
    @Autowired
    protected TokenCipher cipher;
    @Autowired
    protected JwtService jwt;
    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    private PlatformTransactionManager txm;

    protected TransactionTemplate tx;

    @BeforeEach
    void isolateGmailConnections() {
        tx = new TransactionTemplate(txm);
        // Connections left by other tests must never be picked up by this test's syncs.
        jdbc.update("UPDATE gmail_connections SET next_sync_at = NULL, lease_owner = NULL, lease_until = NULL");
    }

    protected User user(String name) {
        String username = (name + SEQ.incrementAndGet()).toLowerCase(Locale.ROOT);
        return accounts.createUser(username, username + "@people.example.test", name + " Test", null, null);
    }

    protected String bearer(User u) {
        return "Bearer " + jwt.issue(users.findById(u.getId()).orElseThrow());
    }

    /** Makes {@code friend} an accepted friend of {@code owner} and links them to a new colleague entry. */
    protected Colleague linkFriend(User owner, User friend) {
        return tx.execute(t -> {
            Friendship f = new Friendship();
            f.setRequester(users.getReferenceById(owner.getId()));
            f.setAddressee(users.getReferenceById(friend.getId()));
            f.setStatus(FriendshipStatus.ACCEPTED);
            f.setRespondedAt(Instant.now());
            friendships.save(f);
            Colleague c = new Colleague();
            c.setOwner(users.getReferenceById(owner.getId()));
            c.setName(friend.getFullName());
            c.setLinkedUser(users.getReferenceById(friend.getId()));
            return colleagues.save(c);
        });
    }

    /** A colleague entry with no account behind it. */
    protected Colleague plainColleague(User owner, String name) {
        return tx.execute(t -> {
            Colleague c = new Colleague();
            c.setOwner(users.getReferenceById(owner.getId()));
            c.setName(name);
            return colleagues.save(c);
        });
    }

    /** An active, monitored Gmail connection that is due now, watching {@link #BANK} for "lunch". */
    protected GmailConnection monitoredGmail(User owner, boolean includesRemarks) {
        // Postgres keeps microseconds; truncate so values read back compare equal.
        Instant hourAgo = Instant.now().minus(Duration.ofHours(1)).truncatedTo(ChronoUnit.MICROS);
        return tx.execute(t -> {
            GmailConnection c = new GmailConnection();
            c.setUser(users.getReferenceById(owner.getId()));
            c.setStatus(GmailStatus.ACTIVE);
            c.setGmailAddress(owner.getUsername() + "@gmail.example.test");
            c.setRefreshTokenEnc(cipher.encrypt("1//refresh-" + owner.getId(), owner.getId()));
            c.setConnectedAt(hourAgo);
            c.setMonitoringSince(hourAgo);
            c.setSyncCursor(hourAgo);
            c.setNextSyncAt(Instant.now().minus(Duration.ofMinutes(1)));
            c.getKeywords().add("lunch");
            c.getSenders().add(new GmailSender(c, BANK, PaymentMethod.BANK_TRANSFER, includesRemarks));
            return connections.save(c);
        });
    }

    protected void makeDue(GmailConnection c) {
        jdbc.update("UPDATE gmail_connections SET next_sync_at = now() - interval '1 minute' WHERE id = ?", c.getId());
    }

    protected void endCooldown(GmailConnection c) {
        jdbc.update("UPDATE gmail_connections SET last_manual_sync_at = now() - interval '1 hour' WHERE id = ?", c.getId());
    }

    /** An alert from {@code from}; {@code verified} adds Gmail's DMARC pass for that domain. */
    protected static FetchedMessage alert(String id, Instant receivedAt, String from, boolean verified, String text) {
        String domain = from.substring(from.indexOf('@') + 1);
        List<MessageHeader> headers = new ArrayList<>();
        if (verified) {
            headers.add(new MessageHeader("Authentication-Results",
                    "mx.google.com; dkim=pass header.i=@" + domain + "; dmarc=pass (p=NONE) header.from=" + domain));
        }
        headers.add(new MessageHeader("From", "Example Bank <" + from + ">"));
        headers.add(new MessageHeader("Subject", "Transaction alert"));
        return new FetchedMessage(id, receivedAt, headers, text);
    }
}

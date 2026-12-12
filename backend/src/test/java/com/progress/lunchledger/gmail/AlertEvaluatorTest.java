package com.progress.lunchledger.gmail;

import com.progress.lunchledger.gmail.AlertEvaluator.Decision;
import com.progress.lunchledger.gmail.AlertEvaluator.Match;
import com.progress.lunchledger.gmail.parse.AlertParser;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

class AlertEvaluatorTest {

    private static final String SENDER = "txn@bank.com.np";
    private static final BigDecimal LIMIT = new BigDecimal("100000");
    private static final Map<String, Match> LINKED = Map.of(
            "ram90", new Match(11L, "Ram", 101L, "ram90"),
            "sita", new Match(12L, "Sita", 102L, "sita"));
    private static final Function<String, Optional<Match>> RESOLVER = name -> Optional.ofNullable(LINKED.get(name));

    private static Decision eval(String text, boolean includesRemarks, boolean authenticated) {
        return AlertEvaluator.evaluate(AlertParser.parse(text, List.of("lunch", "lunchledger")), SENDER, includesRemarks,
                authenticated, LIMIT, RESOLVER);
    }

    @Test
    void creditsAVerifiedCreditForALinkedFriend() {
        Decision d = eval(AlertSamples.fieldCredit("RAM THAPA FT,lunch ram90", "120.00"), true, true);

        assertThat(d.outcome()).isEqualTo(MessageOutcome.CREDITED);
        assertThat(d.amount()).isEqualByComparingTo("120.00");
        assertThat(d.colleagueId()).isEqualTo(11L);
        assertThat(d.payerUserId()).isEqualTo(101L);
    }

    @Test
    void unverifiedSenderGoesToReviewButKeepsWhatWasFound() {
        Decision d = eval(AlertSamples.fieldCredit("lunch ram90", "120.00"), true, false);

        assertThat(d.outcome()).isEqualTo(MessageOutcome.REVIEW);
        assertThat(d.reason()).isEqualTo(ReviewReason.UNVERIFIED_SENDER);
        assertThat(d.amount()).isEqualByComparingTo("120.00");
        assertThat(d.colleagueId()).isEqualTo(11L); // prefilled for the owner
    }

    @Test
    void debitWithTheKeywordGoesToReview() {
        Decision d = eval(AlertSamples.fieldDebit("lunch ram90", "120.00"), true, true);

        assertThat(d.outcome()).isEqualTo(MessageOutcome.REVIEW);
        assertThat(d.reason()).isEqualTo(ReviewReason.NOT_A_CREDIT);
    }

    @Test
    void unknownOrUnlinkedUsernameGoesToReview() {
        Decision d = eval(AlertSamples.fieldCredit("lunch stranger", "120.00"), true, true);

        assertThat(d.outcome()).isEqualTo(MessageOutcome.REVIEW);
        assertThat(d.reason()).isEqualTo(ReviewReason.UNKNOWN_USERNAME);
        assertThat(d.username()).isEqualTo("stranger");
        assertThat(d.colleagueId()).isNull();
    }

    @Test
    void anUnrelatedWordAfterTheKeywordDoesNotBlockTheRealOne() {
        // "lunch hours" in a footer is not a linked friend, so ram90 is the only match
        Decision d = eval(AlertSamples.fieldCredit("lunch ram90", "120.00") + "\nBranch lunch hours: 1-2 PM", true, true);

        assertThat(d.outcome()).isEqualTo(MessageOutcome.CREDITED);
        assertThat(d.colleagueId()).isEqualTo(11L);
    }

    @Test
    void twoLinkedFriendsGoToReview() {
        Decision d = eval(AlertSamples.fieldCredit("lunch ram90 lunch sita", "120.00"), true, true);

        assertThat(d.reason()).isEqualTo(ReviewReason.MULTIPLE_USERNAMES);
    }

    @Test
    void keywordWithoutUsernameGoesToReview() {
        assertThat(eval(AlertSamples.fieldCredit("lunch", "120.00"), true, true).reason()).isEqualTo(ReviewReason.NO_USERNAME);
    }

    @Test
    void currencyMustBeNpr() {
        assertThat(eval("Your a/c has been credited by USD 25.00. Remarks: lunch ram90", true, true).reason())
                .isEqualTo(ReviewReason.WRONG_CURRENCY);
        assertThat(eval("Transaction Type: CREDIT\nTransaction Amount: 25.00\nRemarks: lunch ram90", true, true).reason())
                .isEqualTo(ReviewReason.UNKNOWN_CURRENCY);
    }

    @Test
    void amountMustBeSingleAndSane() {
        assertThat(eval("Transaction Type: CREDIT\nCurrency: NPR\nRemarks: lunch ram90", true, true).reason())
                .isEqualTo(ReviewReason.NO_AMOUNT);
        assertThat(eval("Transaction Type: CREDIT\nCurrency: NPR\nAmount: 100.00\nTxn Amount: 200.00\nRemarks: lunch ram90", true, true).reason())
                .isEqualTo(ReviewReason.AMBIGUOUS_AMOUNT);
        assertThat(eval("Transaction Type: CREDIT\nCurrency: NPR\nAmount: 100.505\nRemarks: lunch ram90", true, true).reason())
                .isEqualTo(ReviewReason.INVALID_AMOUNT);
        assertThat(eval("Transaction Type: CREDIT\nCurrency: NPR\nAmount: 0.00\nRemarks: lunch ram90", true, true).reason())
                .isEqualTo(ReviewReason.INVALID_AMOUNT);
    }

    @Test
    void largeAmountsAreNeverAutomatic() {
        Decision d = eval(AlertSamples.fieldCredit("lunch ram90", "150000.00"), true, true);

        assertThat(d.reason()).isEqualTo(ReviewReason.OVER_LIMIT);
        assertThat(d.amount()).isEqualByComparingTo("150000.00");
    }

    @Test
    void unclearDirectionGoesToReview() {
        assertThat(eval("Currency: NPR\nAmount: 100.00\nRemarks: lunch ram90", true, true).reason())
                .isEqualTo(ReviewReason.UNCLEAR_DIRECTION);
    }

    @Test
    void withoutKeywordFromASenderThatShowsRemarksIsIgnored() {
        Decision d = eval(AlertSamples.fieldCredit("SALARY DEC", "85000.00"), true, true);

        assertThat(d.outcome()).isEqualTo(MessageOutcome.IGNORED);
        assertThat(d.reason()).isEqualTo(ReviewReason.NO_KEYWORD);
    }

    @Test
    void creditFromASenderWithoutRemarksGoesToReviewWithItsAmount() {
        Decision d = eval(AlertSamples.sentenceCredit("1,500.00"), false, true);

        assertThat(d.outcome()).isEqualTo(MessageOutcome.REVIEW);
        assertThat(d.reason()).isEqualTo(ReviewReason.NO_REMARKS);
        assertThat(d.amount()).isEqualByComparingTo("1500.00");
        assertThat(d.colleagueId()).isNull();
    }

    @Test
    void debitFromASenderWithoutRemarksIsIgnored() {
        Decision d = eval(AlertSamples.sentenceDebit("1,500.00"), false, true);

        assertThat(d.outcome()).isEqualTo(MessageOutcome.IGNORED);
    }

    @Test
    void unverifiedCreditFromASenderWithoutRemarksIsFlagged() {
        assertThat(eval(AlertSamples.sentenceCredit("1,500.00"), false, false).reason()).isEqualTo(ReviewReason.UNVERIFIED_SENDER);
    }
}

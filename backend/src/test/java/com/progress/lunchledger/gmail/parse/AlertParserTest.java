package com.progress.lunchledger.gmail.parse;

import com.progress.lunchledger.gmail.AlertSamples;
import com.progress.lunchledger.gmail.parse.AlertParser.Direction;
import com.progress.lunchledger.gmail.parse.AlertParser.ParsedAlert;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AlertParserTest {

    private static final List<String> KEYWORDS = List.of("lunch", "lunchledger");

    @Test
    void readsALabelledCreditAndIgnoresTheBalance() {
        ParsedAlert a = AlertParser.parse(AlertSamples.fieldCredit("RAM THAPA FT,lunch ram90", "120.00"), KEYWORDS);

        assertThat(a.direction()).isEqualTo(Direction.CREDIT);
        assertThat(a.currencies()).containsExactly("NPR");
        assertThat(a.amounts()).containsExactly(new BigDecimal("120.00"));
        assertThat(a.usernames()).containsExactly("ram90");
        assertThat(a.keywordFound()).isTrue();
    }

    @Test
    void readsTheSameAlertFromHtml() {
        String text = HtmlText.toText(AlertSamples.fieldCreditHtml("RAM THAPA FT,lunch ram90", "1,250.50"));

        ParsedAlert a = AlertParser.parse(text, KEYWORDS);

        assertThat(a.direction()).isEqualTo(Direction.CREDIT);
        assertThat(a.currencies()).containsExactly("NPR");
        assertThat(a.amounts()).containsExactly(new BigDecimal("1250.50"));
        assertThat(a.usernames()).containsExactly("ram90");
    }

    @Test
    void labelledDebitIsADebit() {
        ParsedAlert a = AlertParser.parse(AlertSamples.fieldDebit("lunch ram90", "500.00"), KEYWORDS);

        assertThat(a.direction()).isEqualTo(Direction.DEBIT);
    }

    @Test
    void readsASentenceCreditAndIgnoresTheAvailableBalance() {
        ParsedAlert a = AlertParser.parse(AlertSamples.sentenceCredit("4,500.00"), KEYWORDS);

        assertThat(a.direction()).isEqualTo(Direction.CREDIT);
        assertThat(a.currencies()).containsExactly("NPR");
        assertThat(a.amounts()).containsExactly(new BigDecimal("4500.00"));
        assertThat(a.keywordFound()).isFalse();
        assertThat(a.usernames()).isEmpty();
    }

    @Test
    void sentenceDebitIsADebit() {
        ParsedAlert a = AlertParser.parse(AlertSamples.sentenceDebit("1,000.00"), KEYWORDS);

        assertThat(a.direction()).isEqualTo(Direction.DEBIT);
        assertThat(a.amounts()).containsExactly(new BigDecimal("1000.00"));
    }

    @Test
    void walletStyleSentences() {
        ParsedAlert received = AlertParser.parse("You have received Rs. 450 from Ram Thapa. Remarks: lunchledger ram90", KEYWORDS);
        assertThat(received.direction()).isEqualTo(Direction.CREDIT);
        assertThat(received.currencies()).containsExactly("NPR");
        assertThat(received.amounts()).containsExactly(new BigDecimal("450.00"));
        assertThat(received.usernames()).containsExactly("ram90");

        ParsedAlert sent = AlertParser.parse("NPR 300.00 has been sent to Hari. Remarks: lunch hari", KEYWORDS);
        assertThat(sent.direction()).isEqualTo(Direction.DEBIT);
    }

    @Test
    void keywordMatchingIsCaseInsensitiveAndTolerant() {
        assertThat(AlertParser.parse("Remarks: LUNCH RAM90", KEYWORDS).usernames()).containsExactly("ram90");
        assertThat(AlertParser.parse("ref: lunch:ram90.", KEYWORDS).usernames()).containsExactly("ram90");
        assertThat(AlertParser.parse("ref: lunch-ram90, thanks", KEYWORDS).usernames()).containsExactly("ram90");
        assertThat(AlertParser.parse("ref: lunch ram.thapa_90", KEYWORDS).usernames()).containsExactly("ram.thapa_90");
    }

    @Test
    void keywordMustBeAWholeWord() {
        // "lunch" does not match inside "lunchledger" (its own keyword does) or "lunchbox"
        assertThat(AlertParser.parse("lunchledger ram90", List.of("lunch")).keywordFound()).isFalse();
        assertThat(AlertParser.parse("lunchbox ram90", List.of("lunch")).keywordFound()).isFalse();
        assertThat(AlertParser.parse("xlunch ram90", List.of("lunch")).keywordFound()).isFalse();
        assertThat(AlertParser.parse("lunchledger ram90", List.of("lunchledger")).usernames()).containsExactly("ram90");
    }

    @Test
    void theNameMustBeOnTheSameLine() {
        ParsedAlert a = AlertParser.parse("Transaction Reference: lunch\nTransaction Amount: 120.00", KEYWORDS);

        assertThat(a.keywordFound()).isTrue();
        assertThat(a.usernames()).isEmpty();
    }

    @Test
    void keywordWithoutAUsableNameStillCountsAsFound() {
        ParsedAlert a = AlertParser.parse("Remarks: lunch", KEYWORDS);

        assertThat(a.keywordFound()).isTrue();
        assertThat(a.usernames()).isEmpty();
    }

    @Test
    void collectsEveryNameAfterAKeyword() {
        ParsedAlert a = AlertParser.parse("lunch ram90 and lunch sita", KEYWORDS);

        assertThat(a.usernames()).containsExactly("ram90", "sita");
    }

    @Test
    void conflictingDirectionsAreReported() {
        ParsedAlert a = AlertParser.parse("Transaction Type: DEBIT\nYour a/c has been Credited by NPR 100.00", KEYWORDS);

        assertThat(a.direction()).isEqualTo(Direction.CONFLICTING);
    }

    @Test
    void differentAmountsAreAllReported() {
        ParsedAlert a = AlertParser.parse("Transaction Amount: 100.00\nAmount: NPR 250.00", KEYWORDS);

        assertThat(a.amounts()).containsExactlyInAnyOrder(new BigDecimal("100.00"), new BigDecimal("250.00"));
    }

    @Test
    void sameAmountWrittenTwiceIsOneAmount() {
        ParsedAlert a = AlertParser.parse("Transaction Amount: 1,250.00\nYour a/c has been credited by NPR 1250", KEYWORDS);

        assertThat(a.amounts()).containsExactly(new BigDecimal("1250.00"));
    }

    @Test
    void feeAndBalanceFieldsAreNotTheAmount() {
        ParsedAlert a = AlertParser.parse("""
                Transaction Type: CREDIT
                Transaction Amount: NPR 500.00
                Service Charge Amount: 10.00
                Available Balance Amount: 9,999.00
                """, KEYWORDS);

        assertThat(a.amounts()).containsExactly(new BigDecimal("500.00"));
        assertThat(a.currencies()).containsExactly("NPR");
    }

    @Test
    void foreignCurrencyIsReported() {
        ParsedAlert a = AlertParser.parse("Your a/c has been credited by USD 25.00", KEYWORDS);

        assertThat(a.currencies()).containsExactly("USD");
    }

    @Test
    void emptyOrNullTextFindsNothing() {
        ParsedAlert a = AlertParser.parse(null, KEYWORDS);

        assertThat(a.direction()).isEqualTo(Direction.UNKNOWN);
        assertThat(a.amounts()).isEmpty();
        assertThat(a.keywordFound()).isFalse();
    }
}

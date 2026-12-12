package com.progress.lunchledger.gmail.parse;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HtmlTextTest {

    @Test
    void tableCellsBecomeTabSeparatedLines() {
        String text = HtmlText.toText("<table><tr><td>Amount:</td><td>120.00</td></tr><tr><td>Type</td><td>CREDIT</td></tr></table>");

        assertThat(text).isEqualTo("Amount:\t120.00\nType\tCREDIT");
    }

    @Test
    void dropsStylesScriptsAndCommentsAndDecodesEntities() {
        String text = HtmlText.toText("<head><title>x</title><style>p{}</style></head><script>alert(1)</script>"
                + "<!-- hidden --><p>Rs.&nbsp;500 &amp; more&#46; &#x41;</p>");

        assertThat(text).isEqualTo("Rs. 500 & more. A");
    }

    @Test
    void lineBreaksAreKept() {
        assertThat(HtmlText.toText("one<br>two<br/>three")).isEqualTo("one\ntwo\nthree");
    }
}

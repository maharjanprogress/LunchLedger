package com.progress.lunchledger.gmail.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class MimeTextTest {

    private final ObjectMapper json = new ObjectMapper();

    private static String b64(String s, Charset cs) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(cs));
    }

    @Test
    void usesPlainAndHtmlPartsAndSkipsAttachments() throws Exception {
        JsonNode payload = json.readTree("""
                {"mimeType":"multipart/mixed","parts":[
                  {"mimeType":"multipart/alternative","parts":[
                    {"mimeType":"text/plain","filename":"","headers":[{"name":"Content-Type","value":"text/plain; charset=UTF-8"}],
                     "body":{"data":"%s"}},
                    {"mimeType":"text/html","filename":"","body":{"data":"%s"}}
                  ]},
                  {"mimeType":"text/plain","filename":"statement.txt","body":{"data":"%s"}}
                ]}
                """.formatted(
                b64("Please view this email in HTML.", StandardCharsets.UTF_8),
                b64("<table><tr><td>Transaction Amount:</td><td>120.00</td></tr></table>", StandardCharsets.UTF_8),
                b64("Transaction Amount: 99999.00", StandardCharsets.UTF_8)));

        String text = MimeText.extract(payload);

        assertThat(text).contains("Please view this email in HTML.").contains("Transaction Amount:\t120.00")
                .doesNotContain("99999");
    }

    @Test
    void honoursTheDeclaredCharset() throws Exception {
        JsonNode payload = json.readTree("""
                {"mimeType":"text/plain","filename":"","headers":[{"name":"Content-Type","value":"text/plain; charset=\\"ISO-8859-1\\""}],
                 "body":{"data":"%s"}}
                """.formatted(b64("Café 500", StandardCharsets.ISO_8859_1)));

        assertThat(MimeText.extract(payload)).isEqualTo("Café 500");
    }
}

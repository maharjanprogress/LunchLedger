package com.progress.lunchledger.gmail.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.progress.lunchledger.gmail.parse.HtmlText;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pulls readable text out of a Gmail API message payload ({@code format=full}). Attachments are skipped.
 * Plain-text and HTML parts are both used: some banks put only "view in HTML" in the plain part.
 */
public final class MimeText {

    private static final Pattern CHARSET = Pattern.compile("(?i)charset\\s*=\\s*\"?([A-Za-z0-9._:-]+)");
    private static final int MAX_PART_BYTES = 512 * 1024;

    private MimeText() {
    }

    public static String extract(JsonNode payload) {
        List<String> plain = new ArrayList<>();
        List<String> html = new ArrayList<>();
        walk(payload, plain, html, 0);
        StringBuilder sb = new StringBuilder();
        plain.forEach(p -> sb.append(p).append('\n'));
        html.forEach(h -> sb.append(HtmlText.toText(h)).append('\n'));
        return sb.toString().trim();
    }

    private static void walk(JsonNode part, List<String> plain, List<String> html, int depth) {
        if (part == null || part.isMissingNode() || depth > 10) {
            return;
        }
        String mime = part.path("mimeType").asText("").toLowerCase(Locale.ROOT);
        String filename = part.path("filename").asText("");
        if (mime.startsWith("multipart/")) {
            for (JsonNode child : part.path("parts")) {
                walk(child, plain, html, depth + 1);
            }
            return;
        }
        if (!filename.isEmpty()) {
            return; // an attachment
        }
        String data = part.path("body").path("data").asText(null);
        if (data == null || data.isEmpty()) {
            return;
        }
        if (mime.equals("text/plain") || mime.equals("text/html")) {
            byte[] bytes;
            try {
                bytes = Base64.getUrlDecoder().decode(data.replace("=", ""));
            } catch (IllegalArgumentException e) {
                return;
            }
            if (bytes.length > MAX_PART_BYTES) {
                return;
            }
            String text = new String(bytes, charset(part));
            (mime.equals("text/plain") ? plain : html).add(text);
        }
    }

    private static Charset charset(JsonNode part) {
        for (JsonNode h : part.path("headers")) {
            if ("Content-Type".equalsIgnoreCase(h.path("name").asText())) {
                Matcher m = CHARSET.matcher(h.path("value").asText(""));
                if (m.find()) {
                    try {
                        return Charset.forName(m.group(1));
                    } catch (RuntimeException ignored) {
                        // unknown charset: fall back to UTF-8
                    }
                }
            }
        }
        return StandardCharsets.UTF_8;
    }
}

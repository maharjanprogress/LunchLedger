package com.progress.lunchledger.gmail.parse;

import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Turns an alert email's HTML into plain text good enough to read labelled fields from. Table cells end in
 * a tab and rows/blocks in a newline, so {@code <td>Amount:</td><td>120.00</td>} becomes
 * {@code "Amount:\t120.00"}. Deliberately small: alert emails are simple and no HTML is ever rendered.
 */
public final class HtmlText {

    private static final Pattern DROP = Pattern.compile("(?is)<(script|style|head|title)\\b.*?</\\1\\s*>|<!--.*?-->");
    private static final Pattern BR = Pattern.compile("(?i)<br\\s*/?>");
    private static final Pattern BLOCK_END = Pattern.compile("(?i)</(p|div|tr|li|ul|ol|table|tbody|thead|h[1-6]|section|article|header|footer|blockquote)\\s*>");
    private static final Pattern BLOCK_START = Pattern.compile("(?i)<(p|div|tr|li|table|h[1-6])(\\s[^>]*)?>");
    private static final Pattern CELL_END = Pattern.compile("(?i)</t[dh]\\s*>");
    private static final Pattern TAG = Pattern.compile("<[^>]*>");
    private static final Pattern NUMERIC_ENTITY = Pattern.compile("&#(x?)([0-9a-fA-F]{1,6});");

    private HtmlText() {
    }

    public static String toText(String html) {
        if (html == null || html.isEmpty()) {
            return "";
        }
        String s = DROP.matcher(html).replaceAll(" ");
        s = BR.matcher(s).replaceAll("\n");
        s = BLOCK_START.matcher(s).replaceAll("\n");
        s = BLOCK_END.matcher(s).replaceAll("\n");
        s = CELL_END.matcher(s).replaceAll("\t");
        s = TAG.matcher(s).replaceAll("");
        s = decodeEntities(s);
        return tidy(s);
    }

    /** Collapses runs of spaces, keeps one tab between cells, trims lines and drops empty ones. */
    static String tidy(String s) {
        return Arrays.stream(s.replace("\r\n", "\n").replace('\r', '\n').split("\n"))
                .map(line -> line.replaceAll("[ \\x0B\\f]+", " ").replaceAll(" *\\t[\\t ]*", "\t").strip())
                .filter(line -> !line.isEmpty())
                .collect(Collectors.joining("\n"));
    }

    static String decodeEntities(String s) {
        Matcher m = NUMERIC_ENTITY.matcher(s);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            int cp;
            try {
                cp = Integer.parseInt(m.group(2), m.group(1).isEmpty() ? 10 : 16);
            } catch (NumberFormatException e) {
                cp = -1;
            }
            String rep = cp > 0 && Character.isValidCodePoint(cp) ? new String(Character.toChars(cp)) : " ";
            m.appendReplacement(sb, Matcher.quoteReplacement(rep));
        }
        m.appendTail(sb);
        return sb.toString()
                .replace("&nbsp;", " ")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&apos;", "'")
                .replace("&#39;", "'")
                .replace("&rsquo;", "'")
                .replace("&ndash;", "-")
                .replace("&mdash;", "-")
                .replace("&amp;", "&");
    }
}

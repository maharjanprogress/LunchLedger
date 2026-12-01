package com.progress.mailservice.template;

import com.progress.mailservice.InvalidMessageException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Turns a template key and its values into subject, HTML and plain text. */
@Component
@RequiredArgsConstructor
public class EmailRenderer {

    /** The app's identity hues (frontend core/identity.ts), all readable under white initials. */
    private static final List<String> HUES = List.of("#B4461B", "#0E6F86", "#6B3FB8", "#16774A", "#9A5B05",
            "#B0306A", "#3E5BB0", "#5F6B12", "#8A3B2B", "#0D6E64");

    private static final int MAX_SUBJECT = 150;

    private final TemplateEngine emailTemplateEngine;

    public RenderedEmail render(EmailTemplate template, Map<String, String> data) {
        Map<String, String> values = data == null ? Map.of() : data;
        List<String> missing = template.requiredFields().stream()
                .filter(f -> values.get(f) == null || values.get(f).isBlank())
                .toList();
        if (!missing.isEmpty()) {
            throw new InvalidMessageException("Template '" + template.key() + "' is missing " + missing);
        }
        values.forEach((k, v) -> {
            if (k.endsWith("Url")) {
                requireWebUrl(k, v);
            }
        });

        String subject = oneLine(template.subject(values));
        Context ctx = new Context(Locale.ENGLISH);
        values.forEach(ctx::setVariable);
        ctx.setVariable("subject", subject);
        if (values.containsKey("actorName")) {
            ctx.setVariable("actorInitials", initials(values.get("actorName")));
            ctx.setVariable("actorColor", identityColor(values.get("actorId"), values.get("actorName")));
        }
        if (values.containsKey("appUrl")) {
            URI app = URI.create(values.get("appUrl"));
            ctx.setVariable("appHost", app.getPort() == -1 ? app.getHost() : app.getHost() + ":" + app.getPort());
        }

        String base = "email/" + template.key();
        return new RenderedEmail(subject,
                emailTemplateEngine.process(base + ".html", ctx),
                emailTemplateEngine.process(base + ".txt", ctx));
    }

    /** Only http(s) links go into a button; anything else (javascript:, data:) is refused. */
    private static void requireWebUrl(String field, String value) {
        try {
            URI uri = URI.create(value);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if ((scheme.equals("https") || scheme.equals("http")) && uri.getHost() != null) {
                return;
            }
        } catch (IllegalArgumentException ignored) {
            // falls through to the error below
        }
        throw new InvalidMessageException("'" + field + "' is not an http(s) URL");
    }

    /** Subjects are a single header line: no control characters, sensible length. */
    static String oneLine(String s) {
        String flat = s.replaceAll("\\p{Cntrl}+", " ").replaceAll("\\s{2,}", " ").trim();
        return flat.length() <= MAX_SUBJECT ? flat : flat.substring(0, MAX_SUBJECT - 1).trim() + "…";
    }

    /** Same rule as the app's avatars: first and last initial, or the first two letters of a single name. */
    static String initials(String name) {
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) {
            return "?";
        }
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        }
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase(Locale.ROOT);
    }

    static String identityColor(String id, String fallback) {
        long n;
        try {
            n = Long.parseLong(id);
        } catch (NumberFormatException e) {
            n = fallback.hashCode();
        }
        return HUES.get((int) Math.floorMod(n, (long) HUES.size()));
    }
}

package app.ouvira.api.service;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Markdown mínimo do resumo (parágrafos, listas, títulos e negrito) para os e-mails; o resto vira texto. */
final class EmailMarkdown {

    private static final Pattern BOLD = Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final Pattern BULLET = Pattern.compile("^\\s*[-*+]\\s+(.*)$");
    private static final Pattern HEADING = Pattern.compile("^\\s*#{1,6}\\s+(.*)$");

    private EmailMarkdown() {}

    static String toText(String md) {
        StringBuilder out = new StringBuilder();
        for (String line : lines(md)) {
            Matcher h = HEADING.matcher(line);
            Matcher b = BULLET.matcher(line);
            String t = h.matches() ? h.group(1).toUpperCase(Locale.ROOT) : b.matches() ? "- " + b.group(1) : line;
            out.append(BOLD.matcher(t).replaceAll("$1")).append('\n');
        }
        return out.toString().strip();
    }

    static String toHtml(String md) {
        StringBuilder out = new StringBuilder();
        boolean inList = false;
        for (String line : lines(md)) {
            Matcher b = BULLET.matcher(line);
            if (b.matches()) {
                if (!inList) out.append("<ul style=\"margin:0 0 12px 0;padding-left:20px;\">");
                inList = true;
                out.append("<li style=\"margin:0 0 4px 0;font-size:15px;line-height:1.5;color:#0E1A2B;\">")
                        .append(inline(b.group(1))).append("</li>");
                continue;
            }
            if (inList) out.append("</ul>");
            inList = false;
            if (line.isBlank()) continue;
            Matcher h = HEADING.matcher(line);
            if (h.matches()) {
                out.append("<p style=\"margin:0 0 6px 0;font-size:15px;font-weight:700;color:#0E1A2B;\">")
                        .append(inline(h.group(1))).append("</p>");
            } else {
                out.append("<p style=\"margin:0 0 10px 0;font-size:15px;line-height:1.55;color:#0E1A2B;\">")
                        .append(inline(line.strip())).append("</p>");
            }
        }
        if (inList) out.append("</ul>");
        return out.toString();
    }

    private static String inline(String s) {
        return BOLD.matcher(EmailTemplate.escapeHtml(s)).replaceAll("<strong>$1</strong>");
    }

    private static String[] lines(String md) {
        return (md == null ? "" : md.strip()).split("\\R");
    }
}

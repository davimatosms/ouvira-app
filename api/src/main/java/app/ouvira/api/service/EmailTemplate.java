package app.ouvira.api.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Modelos de e-mail em {@code classpath:templates/email/}: troca simples de {@code {{nome}}},
 * sem motor de template ({@code {{{nome}}}} com três chaves entra sem escape, para blocos de HTML montados em Java).
 * No HTML os valores são escapados e os comentários são removidos
 * (eles documentam o modelo e não devem chegar a quem recebe).
 */
final class EmailTemplate {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{\\{\\s*([A-Za-z0-9_]+)\\s*}}}|\\{\\{\\s*([A-Za-z0-9_]+)\\s*}}");
    private static final Pattern HTML_COMMENT = Pattern.compile("<!--.*?-->\\s*", Pattern.DOTALL);

    private EmailTemplate() {
    }

    /** Renderiza {@code templates/email/<name>.html}, escapando os valores. */
    static String html(String name, Map<String, String> vars) {
        String source = HTML_COMMENT.matcher(load(name + ".html")).replaceAll("");
        return fill(name + ".html", source, vars, true);
    }

    /** Renderiza {@code templates/email/<name>.txt}, com os valores como estão. */
    static String text(String name, Map<String, String> vars) {
        return fill(name + ".txt", load(name + ".txt"), vars, false);
    }

    static String fill(String file, String source, Map<String, String> vars, boolean escape) {
        Matcher m = PLACEHOLDER.matcher(source);
        StringBuilder out = new StringBuilder(source.length() + 256);
        while (m.find()) {
            boolean raw = m.group(1) != null;   // {{{nome}}}: HTML já pronto, sem escape
            String key = raw ? m.group(1) : m.group(2);
            String value = vars.get(key);
            if (value == null) {
                throw new IllegalArgumentException("Modelo " + file + " pede {{" + key + "}}, que não foi informado");
            }
            m.appendReplacement(out, Matcher.quoteReplacement(escape && !raw ? escapeHtml(value) : value));
        }
        m.appendTail(out);
        return out.toString();
    }

    static String escapeHtml(String s) {
        StringBuilder b = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&' -> b.append("&amp;");
                case '<' -> b.append("&lt;");
                case '>' -> b.append("&gt;");
                case '"' -> b.append("&quot;");
                case '\'' -> b.append("&#39;");
                default -> b.append(c);
            }
        }
        return b.toString();
    }

    private static String load(String file) {
        String path = "templates/email/" + file;
        try (InputStream in = EmailTemplate.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Modelo de e-mail não encontrado: " + path);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

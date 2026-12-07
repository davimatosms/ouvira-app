package app.ouvira.api.service;

import app.ouvira.api.model.MeetingPlatform;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Acha links de reunião (Meet, Teams, Zoom) em textos de eventos e gera a chave que identifica a sala. */
public final class MeetingLinks {

    /** {@code key} é igual para o mesmo link de reunião, mesmo com parâmetros diferentes na URL. */
    public record Link(MeetingPlatform platform, String url, String key) {}

    private static final Pattern MEET = Pattern.compile("https?://meet\\.google\\.com/([a-z]{3}-[a-z]{4}-[a-z]{3})(?![a-z0-9-])", Pattern.CASE_INSENSITIVE);
    private static final Pattern TEAMS = Pattern.compile(
            "https?://(?:teams\\.microsoft\\.com/(?:l/meetup-join|meet)/|teams\\.live\\.com/meet/)[^\\s\"'<>)\\]]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern ZOOM = Pattern.compile("https?://[a-z0-9.-]*zoom\\.us/j/(\\d{9,12})[^\\s\"'<>)\\]]*", Pattern.CASE_INSENSITIVE);

    private MeetingLinks() {}

    /** Primeiro link de reunião encontrado nos textos, na ordem em que foram passados. */
    public static Optional<Link> find(String... texts) {
        for (String text : texts) {
            if (text == null || text.isBlank()) continue;
            String unescaped = text.replace("&amp;", "&").replace("\\u0026", "&");
            Matcher meet = MEET.matcher(unescaped);
            Matcher teams = TEAMS.matcher(unescaped);
            Matcher zoom = ZOOM.matcher(unescaped);
            // vale o que aparece primeiro no texto
            int m = meet.find() ? meet.start() : Integer.MAX_VALUE;
            int t = teams.find() ? teams.start() : Integer.MAX_VALUE;
            int z = zoom.find() ? zoom.start() : Integer.MAX_VALUE;
            if (m == Integer.MAX_VALUE && t == Integer.MAX_VALUE && z == Integer.MAX_VALUE) continue;
            if (m <= t && m <= z) return Optional.of(meet(meet.group(1)));
            if (t <= z) return Optional.of(teams(trimEnd(teams.group())));
            return Optional.of(new Link(MeetingPlatform.ZOOM, trimEnd(zoom.group()), "ZOOM:" + zoom.group(1)));
        }
        return Optional.empty();
    }

    /** Valida o link colado em "Enviar robô agora": precisa ser só um link de reunião conhecido. */
    public static Optional<Link> parse(String url) {
        if (url == null) return Optional.empty();
        String trimmed = url.trim();
        if (trimmed.contains(" ") || trimmed.length() > 2000) return Optional.empty();
        return find(trimmed);
    }

    private static Link meet(String code) {
        String c = code.toLowerCase(Locale.ROOT);
        return new Link(MeetingPlatform.MEET, "https://meet.google.com/" + c, "MEET:" + c);
    }

    private static Link teams(String url) {
        String path = url.replaceFirst("^https?://", "");
        int q = path.indexOf('?');
        String key = q < 0 ? path : path.substring(0, q);
        try {
            key = URLDecoder.decode(key, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ignored) {
            // mantém a chave como veio
        }
        return new Link(MeetingPlatform.TEAMS, url, "TEAMS:" + key.toLowerCase(Locale.ROOT));
    }

    private static String trimEnd(String url) {
        return url.replaceAll("[.,;]+$", "");
    }
}

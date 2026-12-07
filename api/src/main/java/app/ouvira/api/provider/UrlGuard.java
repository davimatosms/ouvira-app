package app.ouvira.api.provider;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Proteção contra SSRF nos webhooks: só HTTPS, sem usuário na URL, e o servidor só conecta em endereço público.
 * O DNS é resolvido aqui e a conexão usa o endereço já validado (ver {@link SafeWebhookSender}),
 * então trocar o DNS depois da checagem não abre brecha.
 */
public final class UrlGuard {

    /** A URL não é aceita (mensagem em PT-BR, própria para mostrar à pessoa). */
    public static class InvalidUrlException extends Exception {
        public InvalidUrlException(String message) { super(message); }
    }

    /** O endereço de destino é interno ou reservado. */
    public static class BlockedAddressException extends java.io.IOException {
        public BlockedAddressException(String message) { super(message); }
    }

    /** Resolve um nome em endereços (trocável nos testes). */
    @FunctionalInterface
    public interface Resolver {
        InetAddress[] resolve(String host) throws UnknownHostException;
    }

    public static final Resolver SYSTEM = InetAddress::getAllByName;

    private UrlGuard() {}

    /** Valida a forma da URL (sem DNS). */
    public static URI parse(String url) throws InvalidUrlException {
        if (url == null || url.isBlank() || url.length() > 2000) throw new InvalidUrlException("Informe uma URL válida.");
        URI uri;
        try {
            uri = new URI(url.trim());
        } catch (URISyntaxException e) {
            throw new InvalidUrlException("Informe uma URL válida.");
        }
        if (uri.getScheme() == null || !uri.getScheme().toLowerCase(Locale.ROOT).equals("https")) {
            throw new InvalidUrlException("A URL precisa começar com https://.");
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) throw new InvalidUrlException("Informe uma URL válida.");
        if (uri.getUserInfo() != null) throw new InvalidUrlException("A URL não pode ter usuário e senha.");
        int port = uri.getPort();
        if (port != -1 && (port < 1 || port > 65535)) throw new InvalidUrlException("Porta inválida.");
        return uri;
    }

    /** Resolve o nome e devolve só endereços públicos; se algum for interno, recusa tudo. */
    public static List<InetAddress> resolvePublic(String host, Resolver resolver) throws BlockedAddressException, UnknownHostException {
        InetAddress[] all = resolver.resolve(host);
        if (all.length == 0) throw new UnknownHostException(host);
        List<InetAddress> ok = new ArrayList<>();
        for (InetAddress a : all) {
            if (isBlocked(a)) throw new BlockedAddressException("O endereço de destino é interno ou reservado.");
            ok.add(a);
        }
        return ok;
    }

    /** Loopback, qualquer-endereço, link-local, privados, CGNAT, multicast, reservados e ULA IPv6. */
    public static boolean isBlocked(InetAddress a) {
        if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress()
                || a.isSiteLocalAddress() || a.isMulticastAddress()) return true;
        byte[] b = a.getAddress();
        if (a instanceof Inet4Address) return blockedV4(b);
        if (a instanceof Inet6Address) {
            int first = b[0] & 0xff;
            if ((first & 0xfe) == 0xfc) return true;                       // fc00::/7 (ULA)
            if (first == 0xfe && (b[1] & 0xc0) == 0x80) return true;       // fe80::/10
            if (first == 0x20 && b[1] == 0x01 && b[2] == 0x0d && b[3] == (byte) 0xb8) return true; // 2001:db8::/32
            // IPv4 embutido (::ffff:a.b.c.d ou ::a.b.c.d): vale a regra do IPv4
            boolean zeros = true;
            for (int i = 0; i < 10; i++) if (b[i] != 0) zeros = false;
            if (zeros && ((b[10] == (byte) 0xff && b[11] == (byte) 0xff) || (b[10] == 0 && b[11] == 0))) {
                return blockedV4(new byte[]{b[12], b[13], b[14], b[15]});
            }
        }
        return false;
    }

    private static boolean blockedV4(byte[] b) {
        int o1 = b[0] & 0xff, o2 = b[1] & 0xff, o3 = b[2] & 0xff;
        if (o1 == 0 || o1 == 10 || o1 == 127) return true;
        if (o1 == 100 && o2 >= 64 && o2 <= 127) return true;                  // CGNAT
        if (o1 == 169 && o2 == 254) return true;                              // link-local, metadados de nuvem
        if (o1 == 172 && o2 >= 16 && o2 <= 31) return true;
        if (o1 == 192 && o2 == 168) return true;
        if (o1 == 192 && o2 == 0 && o3 == 0) return true;                     // 192.0.0.0/24
        if (o1 == 192 && o2 == 0 && o3 == 2) return true;                     // TEST-NET-1
        if (o1 == 198 && (o2 == 18 || o2 == 19)) return true;                 // benchmark
        if (o1 == 198 && o2 == 51 && o3 == 100) return true;                  // TEST-NET-2
        if (o1 == 203 && o2 == 0 && o3 == 113) return true;                   // TEST-NET-3
        return o1 >= 224;                                                      // multicast e reservados
    }
}

package app.ouvira.api.provider;

import static org.junit.jupiter.api.Assertions.*;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class UrlGuardTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "127.0.0.1", "127.1.2.3", "0.0.0.0", "10.0.0.5", "172.16.0.1", "172.31.255.255", "192.168.1.1",
            "169.254.169.254", "100.64.0.1", "224.0.0.1", "255.255.255.255", "198.18.0.1",
            "::1", "::", "fe80::1", "fc00::1", "fd12:3456::1", "::ffff:127.0.0.1", "::ffff:10.1.2.3", "2001:db8::1"})
    void bloqueiaEnderecosInternosEReservados(String ip) throws Exception {
        assertTrue(UrlGuard.isBlocked(InetAddress.getByName(ip)), ip);
    }

    @ParameterizedTest
    @ValueSource(strings = {"8.8.8.8", "1.1.1.1", "172.15.0.1", "172.32.0.1", "100.63.0.1", "93.184.216.34", "2606:4700:4700::1111"})
    void deixaPassarEnderecosPublicos(String ip) throws Exception {
        assertFalse(UrlGuard.isBlocked(InetAddress.getByName(ip)), ip);
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://example.com/hook", "ftp://example.com", "example.com/hook", "https://user:pass@example.com/", "https:///x", "", "javascript:alert(1)"})
    void soAceitaHttpsSemUsuario(String url) {
        assertThrows(UrlGuard.InvalidUrlException.class, () -> UrlGuard.parse(url));
    }

    @Test
    void aceitaHttpsComPortaECaminho() throws Exception {
        assertEquals("example.com", UrlGuard.parse("https://example.com:8443/a/b?x=1").getHost());
    }

    @Test
    void resolvePublicoRecusaSeAlgumEnderecoForInterno() {
        UrlGuard.Resolver rebinding = host -> new InetAddress[]{
                InetAddress.getByAddress(new byte[]{8, 8, 8, 8}), InetAddress.getByAddress(new byte[]{127, 0, 0, 1})};
        assertThrows(UrlGuard.BlockedAddressException.class, () -> UrlGuard.resolvePublic("evil.example", rebinding));
    }

    @Test
    void nomeQueApontaParaLoopbackEBloqueado() {
        UrlGuard.Resolver loop = host -> new InetAddress[]{InetAddress.getByAddress(new byte[]{127, 0, 0, 1})};
        assertThrows(UrlGuard.BlockedAddressException.class, () -> UrlGuard.resolvePublic("localhost", loop));
    }

    @Test
    void devolveOsEnderecosPublicosResolvidos() throws Exception {
        UrlGuard.Resolver ok = host -> new InetAddress[]{InetAddress.getByAddress(new byte[]{93, (byte) 184, (byte) 216, 34})};
        List<InetAddress> r = UrlGuard.resolvePublic("example.com", ok);
        assertEquals(1, r.size());
    }

    @Test
    void semResolucaoViraUnknownHost() {
        assertThrows(UnknownHostException.class, () -> UrlGuard.resolvePublic("x", h -> new InetAddress[0]));
    }

    @Test
    void senderNaoConectaEmEnderecoInternoNemSegueHttp() {
        SafeWebhookSender sender = new SafeWebhookSender(host -> new InetAddress[]{InetAddress.getByAddress(new byte[]{10, 0, 0, 1})});
        assertThrows(UrlGuard.BlockedAddressException.class, () -> sender.post("https://intranet.example/hook", java.util.Map.of(), new byte[0]));
        assertThrows(java.io.IOException.class, () -> sender.post("http://example.com/hook", java.util.Map.of(), new byte[0]));
    }

    @Test
    void literalDeIpTambemPassaPelaChecagem() {
        SafeWebhookSender sender = new SafeWebhookSender();
        assertThrows(UrlGuard.BlockedAddressException.class, () -> sender.post("https://127.0.0.1/hook", java.util.Map.of(), new byte[0]));
        assertThrows(UrlGuard.BlockedAddressException.class, () -> sender.post("https://169.254.169.254/latest/meta-data", java.util.Map.of(), new byte[0]));
        assertThrows(UrlGuard.BlockedAddressException.class, () -> sender.post("https://[::1]/hook", java.util.Map.of(), new byte[0]));
    }
}

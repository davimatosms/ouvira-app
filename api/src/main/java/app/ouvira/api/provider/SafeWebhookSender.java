package app.ouvira.api.provider;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import javax.net.ssl.SNIHostName;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import org.springframework.stereotype.Component;

/**
 * POST em HTTPS direto no socket, para controlar o endereço: o nome é resolvido por {@link UrlGuard}, só
 * endereços públicos passam e a conexão vai para o IP validado (o certificado é conferido contra o nome).
 * Não segue redirecionamentos e não lê o corpo da resposta, só a linha de status.
 */
@Component
public class SafeWebhookSender implements WebhookSender {

    private static final int CONNECT_TIMEOUT_MS = 5_000;
    private static final int READ_TIMEOUT_MS = 10_000;

    private final UrlGuard.Resolver resolver;

    public SafeWebhookSender() {
        this(UrlGuard.SYSTEM);
    }

    SafeWebhookSender(UrlGuard.Resolver resolver) {
        this.resolver = resolver;
    }

    @Override
    public int post(String url, Map<String, String> headers, byte[] body) throws IOException {
        URI uri;
        try {
            uri = UrlGuard.parse(url);
        } catch (UrlGuard.InvalidUrlException e) {
            throw new IOException(e.getMessage(), e);
        }
        String host = uri.getHost();
        int port = uri.getPort() == -1 ? 443 : uri.getPort();
        List<InetAddress> addresses = UrlGuard.resolvePublic(host, resolver);

        IOException last = null;
        for (InetAddress address : addresses) {
            Socket raw = new Socket();
            try {
                raw.connect(new InetSocketAddress(address, port), CONNECT_TIMEOUT_MS);
                raw.setSoTimeout(READ_TIMEOUT_MS);
                return exchange(raw, uri, host, port, headers, body);
            } catch (IOException e) {
                last = e;
                try { raw.close(); } catch (IOException ignored) { /* já falhou */ }
            }
        }
        throw last != null ? last : new IOException("Sem endereço para conectar.");
    }

    private static int exchange(Socket raw, URI uri, String host, int port, Map<String, String> headers, byte[] body) throws IOException {
        SSLSocket ssl = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault()).createSocket(raw, host, port, true);
        try (ssl) {
            SSLParameters params = ssl.getSSLParameters();
            params.setEndpointIdentificationAlgorithm("HTTPS");
            if (!host.contains(":") && !host.matches("[0-9.]+")) params.setServerNames(List.of(new SNIHostName(host)));
            ssl.setSSLParameters(params);
            ssl.startHandshake();

            String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
            if (uri.getRawQuery() != null) path += "?" + uri.getRawQuery();
            StringBuilder req = new StringBuilder("POST ").append(path).append(" HTTP/1.1\r\n")
                    .append("Host: ").append(uri.getPort() == -1 ? host : host + ":" + port).append("\r\n")
                    .append("Content-Length: ").append(body.length).append("\r\n")
                    .append("Connection: close\r\n");
            headers.forEach((k, v) -> req.append(k).append(": ").append(v.replaceAll("[\\r\\n]", " ")).append("\r\n"));
            req.append("\r\n");
            OutputStream out = ssl.getOutputStream();
            out.write(req.toString().getBytes(StandardCharsets.ISO_8859_1));
            out.write(body);
            out.flush();

            BufferedReader in = new BufferedReader(new InputStreamReader(ssl.getInputStream(), StandardCharsets.ISO_8859_1));
            String status = in.readLine();
            String[] parts = status == null ? new String[0] : status.split(" ");
            if (parts.length < 2 || !parts[0].startsWith("HTTP/")) throw new IOException("Resposta HTTP inválida.");
            try {
                return Integer.parseInt(parts[1]);
            } catch (NumberFormatException e) {
                throw new IOException("Resposta HTTP inválida.");
            }
        }
    }
}

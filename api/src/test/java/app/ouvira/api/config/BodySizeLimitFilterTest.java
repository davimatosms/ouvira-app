package app.ouvira.api.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class BodySizeLimitFilterTest {

    private final BodySizeLimitFilter filter = new BodySizeLimitFilter(10, new ObjectMapper());

    private static MockHttpServletRequest req(String type, byte[] body) {
        MockHttpServletRequest r = new MockHttpServletRequest("POST", "/api/x");
        r.setContentType(type);
        r.setContent(body);
        return r;
    }

    @Test
    void corpoDentroDoLimitePassa() throws Exception {
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicReference<Boolean> passou = new AtomicReference<>(false);
        filter.doFilter(req("application/json", "{\"a\":1}".getBytes()), res, (rq, rs) -> passou.set(true));
        assertThat(passou.get()).isTrue();
        assertThat(res.getStatus()).isEqualTo(200);
    }

    @Test
    void contentLengthAcimaDoLimiteDa413EmPortugues() throws Exception {
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicReference<Boolean> passou = new AtomicReference<>(false);
        filter.doFilter(req("application/json", new byte[11]), res, (rq, rs) -> passou.set(true));
        assertThat(passou.get()).isFalse();
        assertThat(res.getStatus()).isEqualTo(413);
        assertThat(res.getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).contains("passa do limite");
    }

    @Test
    void multipartNaoPassaPorEsteLimite() throws Exception {
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicReference<Boolean> passou = new AtomicReference<>(false);
        filter.doFilter(req("multipart/form-data; boundary=x", new byte[100]), res, (rq, rs) -> passou.set(true));
        assertThat(passou.get()).isTrue();
    }

    @Test
    void semContentLengthParaDeLerAoPassarDoLimite() throws Exception {
        MockHttpServletRequest r = new MockHttpServletRequest("POST", "/api/x") {
            @Override public long getContentLengthLong() { return -1; }
            @Override public int getContentLength() { return -1; }
        };
        r.setContentType("text/plain");
        r.setContent(new byte[50]);
        AtomicReference<HttpServletRequest> visto = new AtomicReference<>();
        filter.doFilter(r, new MockHttpServletResponse(), (rq, rs) -> visto.set((HttpServletRequest) rq));
        assertThatThrownBy(() -> visto.get().getInputStream().readAllBytes())
                .isInstanceOf(IOException.class).hasMessageContaining("limite");
    }
}

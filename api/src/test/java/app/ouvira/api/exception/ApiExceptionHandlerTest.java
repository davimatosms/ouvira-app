package app.ouvira.api.exception;

import static org.junit.jupiter.api.Assertions.*;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxy;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;

class ApiExceptionHandlerTest {

    @Test
    void erroInesperadoDa500GenericoMasFicaNoLog() {
        Logger logger = (Logger) LoggerFactory.getLogger(ApiExceptionHandler.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            var boom = new IllegalStateException("estourou");
            var res = new ApiExceptionHandler().generic(boom);

            assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, res.getStatusCode());
            assertEquals("Algo deu errado. Tente de novo em instantes.", res.getBody().message());
            assertEquals(1, appender.list.size());
            assertEquals(Level.ERROR, appender.list.get(0).getLevel());
            assertSame(boom, ((ThrowableProxy) appender.list.get(0).getThrowableProxy()).getThrowable());
        } finally {
            logger.detachAppender(appender);
        }
    }

    @Test
    void limiteComTempoDeEsperaMandaRetryAfter() {
        var res = new ApiExceptionHandler().tooMany(new TooManyRequestsException("Espere.", 40));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, res.getStatusCode());
        assertEquals("40", res.getHeaders().getFirst("Retry-After"));
        assertEquals("Espere.", res.getBody().message());
    }

    @Test
    void limiteSemTempoConhecidoNaoMandaRetryAfter() {
        var res = new ApiExceptionHandler().tooMany(new TooManyRequestsException());

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, res.getStatusCode());
        assertNull(res.getHeaders().getFirst("Retry-After"));
    }
}

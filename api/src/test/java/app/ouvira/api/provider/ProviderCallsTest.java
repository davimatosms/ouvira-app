package app.ouvira.api.provider;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ProviderCallsTest {

    @Test
    void detalheDoErroMostraOMotivoDoGoogle() {
        String body = """
                {"error": {"errors": [{"domain": "global", "reason": "badRequest", "message": "Bad Request"}],
                 "code": 400, "message": "Bad Request"}}
                """;
        String d = ProviderCalls.errorDetail(body);
        assertTrue(d.contains("badRequest"), d);
        assertFalse(d.contains("\n"), "uma linha só");
    }

    @Test
    void detalheDoErroNuncaLevaToken() {
        String body = "{\"error\":\"invalid_grant\",\"access_token\":\"ya29.SEGREDO-1\",\"refresh_token\": \"1//SEGREDO-2\","
                + "\"client_secret\":\"SEGREDO-3\",\"msg\":\"Authorization: Bearer SEGREDO-4\"} code=SEGREDO-5&x=1 ya29.SEGREDO-6";
        String d = ProviderCalls.errorDetail(body);
        assertFalse(d.contains("SEGREDO"), d);
        assertTrue(d.contains("invalid_grant"), d);
    }

    @Test
    void detalheDoErroCortaECobreCorpoVazio() {
        assertEquals("(sem corpo)", ProviderCalls.errorDetail(""));
        assertEquals("(sem corpo)", ProviderCalls.errorDetail(null));
        assertTrue(ProviderCalls.errorDetail("x".repeat(1000)).length() <= 300);
    }
}

package app.ouvira.api.config.security;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.junit.jupiter.api.Test;

class AdminAccessTest {

    @Test
    void emailsBaseSemOMaisAlgo() {
        var admins = new AdminAccess(" Davi+Teste@X.com , ana@y.com ");
        assertEquals(Set.of("davi@x.com", "ana@y.com"), admins.baseEmails());
    }

    @Test
    void tiraSoOMaisAntesDaArroba() {
        assertEquals("davi@x.com", AdminAccess.withoutPlusTag("davi+lista@x.com"));
        assertEquals("davi@x.com", AdminAccess.withoutPlusTag("davi@x.com"));
        assertEquals("davi@x+y.com", AdminAccess.withoutPlusTag("davi@x+y.com"));
    }
}

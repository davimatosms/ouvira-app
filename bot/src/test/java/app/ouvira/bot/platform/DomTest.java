package app.ouvira.bot.platform;

import static org.junit.jupiter.api.Assertions.*;

import com.microsoft.playwright.PlaywrightException;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class DomTest {

    private final FakePage fake = new FakePage();

    @Test
    void visibleDizSeOSeletorEstaNaTela() {
        fake.visible.add("#sair");
        assertTrue(Dom.visible(fake.page, "#sair"));
        assertFalse(Dom.visible(fake.page, "#outro"));
    }

    @Test
    void visibleNaoLancaQuandoOPlaywrightFalha() {
        fake.broken.add("#sair");
        assertFalse(Dom.visible(fake.page, "#sair"));
    }

    @Test
    void textVisibleProcuraOTextoNaTela() {
        fake.texts.add("Someone will let you in soon");
        assertTrue(Dom.textVisible(fake.page, Pattern.compile("let you in", Pattern.CASE_INSENSITIVE)));
        assertFalse(Dom.textVisible(fake.page, Pattern.compile("meeting has ended")));
    }

    @Test
    void textVisibleNaoLancaQuandoOPlaywrightFalha() {
        fake.texts.add("meeting has ended");
        fake.brokenText = true;
        assertFalse(Dom.textVisible(fake.page, Pattern.compile("meeting has ended")));
    }

    @Test
    void clickAnyClicaNoPrimeiroSeletorVisivelDaLista() {
        fake.visible.addAll(List.of("#b", "#c"));
        assertTrue(Dom.clickAny(fake.page, 1000, "#a", "#b", "#c"));
        assertEquals(List.of("#b"), fake.clicked);
        assertEquals(0, fake.waits, "achou na primeira volta, sem esperar");
    }

    @Test
    void clickAnyPulaOSeletorQueFalhaETentaOProximo() {
        fake.broken.add("#a");
        fake.visible.addAll(List.of("#b", "#c"));
        fake.brokenClick.add("#b");
        assertTrue(Dom.clickAny(fake.page, 1000, "#a", "#b", "#c"));
        assertEquals(List.of("#c"), fake.clicked);
    }

    @Test
    void clickAnyEsperaOSeletorAparecer() {
        fake.appearsAfterWaits.put("#entrar", 3);
        assertTrue(Dom.clickAny(fake.page, 5000, "#entrar"));
        assertEquals(List.of("#entrar"), fake.clicked);
        assertEquals(3, fake.waits);
    }

    @Test
    void clickAnyDevolveFalsoQuandoONadaApareceNoTempo() {
        long start = System.currentTimeMillis();
        assertFalse(Dom.clickAny(fake.page, 40, "#a", "#b"));
        assertTrue(System.currentTimeMillis() - start >= 40, "esperou o tempo pedido");
        assertTrue(fake.waits >= 1);
        assertTrue(fake.clicked.isEmpty());
    }

    @Test
    void waitAnyDevolveOPrimeiroSeletorVisivel() {
        fake.visible.add("#nome2");
        Dom.waitAny(fake.page, 1000, "campo de nome", "#nome1", "#nome2").fill("Ouvira");
        assertEquals("Ouvira", fake.filled.get("#nome2"));
        assertNull(fake.filled.get("#nome1"));
    }

    @Test
    void waitAnyEsperaOSeletorAparecer() {
        fake.appearsAfterWaits.put("#nome", 2);
        Dom.waitAny(fake.page, 5000, "campo de nome", "#nome").fill("Ouvira");
        assertEquals("Ouvira", fake.filled.get("#nome"));
        assertEquals(2, fake.waits);
    }

    @Test
    void waitAnyLancaComONomeDoQueProcurouQuandoOTempoAcaba() {
        fake.broken.add("#a");
        var e = assertThrows(IllegalStateException.class, () -> Dom.waitAny(fake.page, 40, "campo de nome do Meet", "#a", "#b"));
        assertEquals("Não encontrei na tela: campo de nome do Meet", e.getMessage());
        assertTrue(fake.waits >= 1);
    }

    @Test
    void goneSoComAAbaFechadaOuTravada() {
        assertFalse(Dom.gone(fake.page), "aba aberta e respondendo");
        fake.probeError = new PlaywrightException("Target crashed");
        assertTrue(Dom.gone(fake.page), "aba travou");
        fake.probeError = new PlaywrightException("Target page, context or browser has been closed");
        assertTrue(Dom.gone(fake.page), "navegador fechou");
        fake.probeError = null;
        fake.closed = true;
        assertTrue(Dom.gone(fake.page));
    }

    @Test
    void goneNaoContaUmErroPassageiroDaPagina() {
        fake.probeError = new PlaywrightException("Execution context was destroyed, most likely because of a navigation");
        assertFalse(Dom.gone(fake.page));
        fake.probeError = new PlaywrightException("Timeout 30000ms exceeded");
        assertFalse(Dom.gone(fake.page));
    }
}

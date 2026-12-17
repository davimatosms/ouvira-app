package app.ouvira.bot.platform;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.PlaywrightException;
import java.util.regex.Pattern;

/** Atalhos de Playwright que nunca lançam: na reunião, "não achei na tela agora" é uma resposta normal. */
final class Dom {

    private Dom() {}

    static boolean visible(Page page, String selector) {
        try {
            return page.locator(selector).first().isVisible();
        } catch (PlaywrightException e) {
            return false;
        }
    }

    static boolean textVisible(Page page, Pattern text) {
        try {
            return page.getByText(text).first().isVisible();
        } catch (PlaywrightException e) {
            return false;
        }
    }

    /** Erros do Playwright que querem dizer que a aba não volta mais: travou ou foi fechada (#394). */
    private static final Pattern GONE = Pattern.compile("crash|has been closed|browser has disconnected", Pattern.CASE_INSENSITIVE);

    /**
     * A aba fechou ou travou? Consulta a página com o mínimo possível. Um erro passageiro, como a página navegando
     * ("Execution context was destroyed"), não conta: só o fechamento ou a queda do navegador.
     */
    static boolean gone(Page page) {
        try {
            if (page.isClosed()) return true;
            page.evaluate("1");
            return false;
        } catch (PlaywrightException e) {
            return e.getMessage() != null && GONE.matcher(e.getMessage()).find();
        }
    }

    /** Clica no primeiro seletor visível da lista, esperando até {@code timeoutMs}. */
    static boolean clickAny(Page page, double timeoutMs, String... selectors) {
        long end = System.currentTimeMillis() + (long) timeoutMs;
        do {
            for (String s : selectors) {
                try {
                    Locator l = page.locator(s).first();
                    if (l.isVisible()) {
                        l.click(new Locator.ClickOptions().setTimeout(3000));
                        return true;
                    }
                } catch (PlaywrightException e) {
                    // outro seletor ou próxima volta
                }
            }
            page.waitForTimeout(300);
        } while (System.currentTimeMillis() < end);
        return false;
    }

    /** Espera um dos seletores aparecer e devolve o primeiro encontrado, ou lança com a lista tentada. */
    static Locator waitAny(Page page, double timeoutMs, String what, String... selectors) {
        long end = System.currentTimeMillis() + (long) timeoutMs;
        do {
            for (String s : selectors) {
                try {
                    Locator l = page.locator(s).first();
                    if (l.isVisible()) return l;
                } catch (PlaywrightException e) {
                    // tenta o próximo
                }
            }
            page.waitForTimeout(300);
        } while (System.currentTimeMillis() < end);
        throw new IllegalStateException("Não encontrei na tela: " + what);
    }
}

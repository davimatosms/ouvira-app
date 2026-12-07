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

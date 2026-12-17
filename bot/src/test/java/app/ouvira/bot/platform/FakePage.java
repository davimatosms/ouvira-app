package app.ouvira.bot.platform;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.PlaywrightException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Página falsa do Playwright para testar as plataformas sem navegador e sem reunião real. Descreve só o que as
 * classes de plataforma perguntam: quais seletores estão visíveis, que textos aparecem na tela, o que o
 * {@code evaluate} devolve e as mensagens do chat. Qualquer outro método do Playwright lança, para o teste não
 * passar por engano.
 */
final class FakePage {

    /** Seletores visíveis agora. */
    final Set<String> visible = new HashSet<>();
    /** Seletores cujo {@code isVisible()} lança (elemento sumiu no meio da consulta, por exemplo). */
    final Set<String> broken = new HashSet<>();
    /** Seletores cujo {@code click()} lança. */
    final Set<String> brokenClick = new HashSet<>();
    /** Seletores que só ficam visíveis depois de N esperas ({@code waitForTimeout}). */
    final Map<String, Integer> appearsAfterWaits = new HashMap<>();
    /** Textos visíveis na tela (o {@code getByText} procura nestes). */
    final List<String> texts = new ArrayList<>();
    /** Se verdadeiro, o {@code getByText} lança. */
    boolean brokenText;
    /** Resultado do {@code evaluate}, pelo argumento (o seletor do botão de pessoas). */
    final Map<String, Object> evaluateResults = new HashMap<>();
    /** Se não nulo, o {@code evaluate} lança este erro. */
    RuntimeException evaluateError;
    /** A aba foi fechada ({@code isClosed()}). */
    boolean closed;
    /** Se não nulo, a consulta mínima à página ({@code evaluate} sem argumento) lança este erro: aba travada, por exemplo. */
    RuntimeException probeError;
    /** Textos devolvidos por {@code allInnerTexts()}, pelo seletor. */
    final Map<String, List<String>> innerTexts = new HashMap<>();
    /** Seletores cujo {@code allInnerTexts()} lança. */
    final Set<String> brokenInnerTexts = new HashSet<>();

    /** Seletores clicados, na ordem. */
    final List<String> clicked = new ArrayList<>();
    /** O que foi digitado em cada seletor. */
    final Map<String, String> filled = new HashMap<>();
    int waits;

    final Page page = proxy(Page.class, (p, m, args) -> switch (m.getName()) {
        case "locator" -> locator((String) args[0]);
        case "getByText" -> textLocator((Pattern) args[0]);
        case "evaluate" -> args.length > 1 ? evaluate((String) args[1]) : probe();
        case "isClosed" -> closed;
        case "navigate" -> null;
        case "waitForTimeout" -> {
            waits++;
            Thread.sleep(1);
            yield null;
        }
        case "toString" -> "FakePage";
        case "hashCode" -> System.identityHashCode(p);
        case "equals" -> p == args[0];
        default -> throw new UnsupportedOperationException("FakePage não simula Page." + m.getName());
    });

    private boolean isVisible(String selector) {
        if (broken.contains(selector)) throw new PlaywrightException("elemento sumiu: " + selector);
        Integer after = appearsAfterWaits.get(selector);
        if (after != null) return waits >= after;
        return visible.contains(selector);
    }

    private Object evaluate(String arg) {
        if (evaluateError != null) throw evaluateError;
        return evaluateResults.getOrDefault(arg, -1);
    }

    private Object probe() {
        if (probeError != null) throw probeError;
        return 1;
    }

    private Locator locator(String selector) {
        Locator[] self = new Locator[1];
        self[0] = proxy(Locator.class, (p, m, args) -> switch (m.getName()) {
            case "first" -> self[0];
            case "isVisible" -> isVisible(selector);
            case "click" -> {
                if (brokenClick.contains(selector)) throw new PlaywrightException("clique falhou: " + selector);
                clicked.add(selector);
                yield null;
            }
            case "fill" -> {
                filled.put(selector, (String) args[0]);
                yield null;
            }
            case "allInnerTexts" -> {
                if (brokenInnerTexts.contains(selector)) throw new PlaywrightException("chat sumiu");
                yield List.copyOf(innerTexts.getOrDefault(selector, List.of()));
            }
            case "toString" -> "Locator(" + selector + ")";
            case "hashCode" -> System.identityHashCode(p);
            case "equals" -> p == args[0];
            default -> throw new UnsupportedOperationException("FakePage não simula Locator." + m.getName());
        });
        return self[0];
    }

    private Locator textLocator(Pattern pattern) {
        return proxy(Locator.class, (p, m, args) -> switch (m.getName()) {
            case "first" -> p;
            case "isVisible" -> {
                if (brokenText) throw new PlaywrightException("página recarregando");
                yield texts.stream().anyMatch(t -> pattern.matcher(t).find());
            }
            case "toString" -> "TextLocator(" + pattern + ")";
            case "hashCode" -> System.identityHashCode(p);
            case "equals" -> p == args[0];
            default -> throw new UnsupportedOperationException("FakePage não simula Locator." + m.getName());
        });
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler);
    }
}

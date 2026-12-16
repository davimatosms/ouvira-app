package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SnippetsTest {

    @Test
    void textoCurtoVoltaInteiro() {
        assertEquals("Fechamos o orçamento de março.", Snippets.around("Fechamos o  orçamento\nde março.", "ORÇAMENTO"));
    }

    @Test
    void semOcorrenciaOuBuscaVaziaDaNull() {
        assertNull(Snippets.around("nada aqui", "prazo"));
        assertNull(Snippets.around("nada aqui", ""));
        assertNull(Snippets.around(null, "prazo"));
    }

    @Test
    void textoLongoCortaEmEspacoEmVoltaDaBusca() {
        String antes = "palavra ".repeat(40);
        String depois = " outra".repeat(40);
        String s = Snippets.around(antes + "prazo final" + depois, "prazo");
        assertTrue(s.startsWith("…"));
        assertTrue(s.endsWith("…"));
        assertTrue(s.contains("prazo final"));
        assertTrue(s.length() <= Snippets.SIZE + 2, s);
        String meio = s.substring(1, s.length() - 1);
        assertFalse(meio.startsWith(" ") || meio.endsWith(" "));
        assertTrue(meio.startsWith("palavra"), meio);
    }

    @Test
    void containsIgnoraMaiusculas() {
        assertTrue(Snippets.contains("Daily de Produto", "daily"));
        assertFalse(Snippets.contains(null, "daily"));
        assertFalse(Snippets.contains("Daily", ""));
    }
}

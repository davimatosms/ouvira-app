package app.ouvira.bot;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ChatCommandsTest {

    @Test
    void reconheceOComandoDeSair() {
        assertTrue(ChatCommands.isOptOut("/sair-ouvira"));
        assertTrue(ChatCommands.isOptOut("  /SAIR-OUVIRA \n"));
        assertTrue(ChatCommands.isOptOut("/sair ouvira"));
        assertTrue(ChatCommands.isOptOut("opt out"));
    }

    @Test
    void oAvisoDoProprioRoboNaoDisparaOComando() {
        assertFalse(ChatCommands.isOptOut(BotConfig.DEFAULT_NOTICE), "o aviso cita o comando no meio de um texto");
        assertFalse(ChatCommands.isOptOut("pessoal, quem quiser digita /sair-ouvira"));
        assertFalse(ChatCommands.isOptOut("sair"));
        assertFalse(ChatCommands.isOptOut(null));
        assertFalse(ChatCommands.isOptOut(""));
    }
}

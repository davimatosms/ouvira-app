package app.ouvira.bot;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource(delimiter = '|', textBlock = """
            /sair-ouvira.                              | true
            /sair-ouvira!                              | true
            /sair-ouvira?                              | true
            /SAIR-OUVIRA!!                             | true
            /sair-ouvira por favor                     | true
            /sair-ouvira, por favor                    | true
            /sair ouvira agora                         | true
            /ouvira sair.                              | true
            /opt-out please                            | true
            opt out.                                   | true
            sair-ouvira!                               | true
            /sáir-ôuvira                               | true
            alguém sabe o que faz /sair-ouvira?        | false
            /sair-ouvirax                              | false
            /sair                                      | false
            opt out é uma opção?                       | false
            sair-ouvira agora                          | false
            .                                          | false
            """)
    void variacoesDoComando(String message, boolean optOut) {
        assertEquals(optOut, ChatCommands.isOptOut(message));
    }
}

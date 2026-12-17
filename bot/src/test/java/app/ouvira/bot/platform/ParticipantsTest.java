package app.ouvira.bot.platform;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Como o texto do painel de pessoas vira a lista de nomes que vai para a API (#333). */
class ParticipantsTest {

    @Test
    void tiraOsParentesesDoFimEFicaSoComAPrimeiraLinha() {
        assertEquals("Ana Souza", Participants.clean("Ana Souza (You)"));
        assertEquals("Bruno", Participants.clean("Bruno (Presenting) (Host)"));
        assertEquals("Carla Dias", Participants.clean("  Carla   Dias\nMeeting host\n"));
        assertEquals("Dora (RH) Lima", Participants.clean("Dora (RH) Lima"), "parênteses no meio fazem parte do nome");
        assertEquals("", Participants.clean("\n  \n"));
        assertEquals("", Participants.clean(null));
    }

    @Test
    void semORoboSemVaziosESemRepetir() {
        var names = Participants.names(List.of("Ana", "ouvira notetaker (You)", "", "ANA", "Bruno"), "Ouvira Notetaker");

        assertEquals(List.of("Ana", "Bruno"), names);
    }

    @Test
    void cortaNomesLongosELimitaAQuantidade() {
        assertEquals(Participants.MAX_LENGTH, Participants.clean("x".repeat(500)).length());

        List<String> many = new ArrayList<>();
        for (int i = 0; i < 400; i++) many.add("Pessoa " + i);
        var names = Participants.names(many, "Ouvira Notetaker");

        assertEquals(Participants.MAX_NAMES, names.size());
        assertEquals("Pessoa 0", names.get(0));
    }

    @Test
    void oItemMarcadoComoVoceEOProprioRoboMesmoComOutroNome() {
        // logado na conta Google (#405), o Meet mostra o nome da conta, não o nome das configurações do robô
        var names = Participants.names(List.of("Ouvira Notetaker (You)", "Ana Souza", "Notas da Ana (Você)\nHost",
                "Bruno (Eu) (Apresentando)", "Carla (Presenting)"), "Notas da Ana");
        assertEquals(List.of("Ana Souza", "Carla"), names);
    }

    @Test
    void soAMarcaNoFimDaPrimeiraLinhaContaComoVoce() {
        assertFalse(Participants.self("Você Silva"));
        assertFalse(Participants.self("Ana\n(You)"), "a marca precisa estar na linha do nome");
        assertFalse(Participants.self("Eu (Convidado)"));
        assertTrue(Participants.self("Ana (you)"));
        assertTrue(Participants.self("Ana (Voce)"));
    }
}

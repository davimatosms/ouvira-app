package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;

import app.ouvira.api.provider.CalendarProvider.Attendee;
import java.util.List;
import org.junit.jupiter.api.Test;

class ParticipantMatcherTest {

    Attendee ana = new Attendee("ana.souza@cliente.com", "Ana Souza", false);
    Attendee bruno = new Attendee("bruno_lima2@cliente.com", null, false);
    Attendee carla = new Attendee("carla@cliente.com", "Carla Dias", false);

    @Test
    void bateNomeDaAgendaIgnorandoAcentoCaixaEParenteses() {
        assertThat(ParticipantMatcher.match(List.of("  ANA  SOUZA (Convidado)"), List.of(ana, carla))).containsExactly(ana);
        assertThat(ParticipantMatcher.match(List.of("Carla Días"), List.of(ana, carla))).containsExactly(carla);
    }

    @Test
    void bateParteAntesDoArrobaQuandoNaoHaNome() {
        assertThat(ParticipantMatcher.match(List.of("Bruno Lima"), List.of(ana, bruno))).containsExactly(bruno);
    }

    @Test
    void convidadoQueNaoEntrouNaoRecebe() {
        assertThat(ParticipantMatcher.match(List.of("Ana Souza"), List.of(ana, bruno, carla))).containsExactly(ana);
    }

    @Test
    void nomeParecidoOuParcialNaoBasta() {
        assertThat(ParticipantMatcher.match(List.of("Ana", "Souza", "Ana S."), List.of(ana))).isEmpty();
    }

    @Test
    void nomeQueBateComDoisConvidadosNaoMandaParaNenhum() {
        Attendee outraAna = new Attendee("ana.souza@outra.com", "Ana Souza", false);
        assertThat(ParticipantMatcher.match(List.of("Ana Souza"), List.of(ana, outraAna))).isEmpty();
    }

    @Test
    void naoRepete() {
        assertThat(ParticipantMatcher.match(List.of("Ana Souza", "ana souza"), List.of(ana))).containsExactly(ana);
    }
}

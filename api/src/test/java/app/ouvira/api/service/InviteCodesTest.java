package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class InviteCodesTest {

    @Test
    void geraEmQuatroGruposSemLetrasConfusas() {
        String code = InviteCodes.generate();
        assertThat(code).matches("[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}");
        assertThat(code).doesNotContain("I", "L", "O", "0", "1");
    }

    @Test
    void codigosNaoSeRepetem() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 1000; i++) seen.add(InviteCodes.generate());
        assertThat(seen).hasSize(1000);
    }

    @Test
    void normalizaCaixaEspacosEHifens() {
        assertThat(InviteCodes.normalize(" abcd-efgh jkmn-pqrs ")).isEqualTo("ABCDEFGHJKMNPQRS");
        assertThat(InviteCodes.normalize("ABCD")).isNull();
        assertThat(InviteCodes.normalize("ABCD-EFGH-JKMN-PQR0")).isNull(); // 0 não existe no alfabeto
        assertThat(InviteCodes.normalize(null)).isNull();
    }

    @Test
    void hashEDeterministicoEDiferenteDoCodigo() {
        String h = InviteCodes.hash("ABCDEFGHJKMNPQRS");
        assertThat(h).hasSize(64).isEqualTo(InviteCodes.hash("ABCDEFGHJKMNPQRS")).doesNotContain("ABCD");
    }
}

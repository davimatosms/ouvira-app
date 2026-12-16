package app.ouvira.api.it;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.api.dto.MeetingSummaryResponse;
import app.ouvira.api.exception.BadRequestException;
import app.ouvira.api.service.MeetingService;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;

/** #186: GET /api/meetings em páginas, com cursor pela última reunião (inclusive reuniões criadas no mesmo instante). */
@EnabledIfEnvironmentVariable(named = "OUVIRA_IT", matches = "true")
class PaginacaoReunioesPostgresIT extends PostgresIT {

    @Autowired MeetingService meetings;

    private void reuniao(long owner, String title, String createdAt) {
        jdbc.update("INSERT INTO meeting (owner_id, title, status, created_at) VALUES (?, ?, 'DONE', ?::timestamptz)",
                owner, title, createdAt);
    }

    private static List<String> titulos(List<MeetingSummaryResponse> items) {
        return items.stream().map(MeetingSummaryResponse::title).toList();
    }

    @Test
    void percorreTodasAsPaginasSemRepetirNemPular() {
        long ana = novoUsuario("ana@teste.dev");
        long bia = novoUsuario("bia@teste.dev");
        reuniao(ana, "R1", "2026-12-01T10:00:00Z");
        reuniao(ana, "R2", "2026-12-02T10:00:00Z");
        // três no mesmo instante: o desempate é pela ordem de criação
        reuniao(ana, "R3", "2026-12-03T10:00:00Z");
        reuniao(ana, "R4", "2026-12-03T10:00:00Z");
        reuniao(ana, "R5", "2026-12-03T10:00:00Z");
        reuniao(ana, "R6", "2026-12-04T10:00:00.123456Z");
        reuniao(bia, "Da Bia", "2026-12-05T10:00:00Z");

        List<String> vistos = new ArrayList<>();
        String before = null;
        int paginas = 0;
        do {
            var page = meetings.page(ana, null, null, 2, before);
            vistos.addAll(titulos(page.items()));
            before = page.nextCursor() == null ? null : page.nextCursor().toString();
            paginas++;
        } while (before != null && paginas < 10);

        assertEquals(List.of("R6", "R5", "R4", "R3", "R2", "R1"), vistos);
        assertEquals(3, paginas);
    }

    @Test
    void semLimiteDevolveAte50EFiltrosContinuamValendo() {
        long ana = novoUsuario("ana@teste.dev");
        for (int i = 0; i < 51; i++) reuniao(ana, "Daily " + i, "2026-12-01T10:00:00Z");
        reuniao(ana, "Entrevista", "2026-12-02T10:00:00Z");

        var primeira = meetings.page(ana, null, null, null, null);
        assertEquals(50, primeira.items().size());
        assertNotNull(primeira.nextCursor());

        var busca = meetings.page(ana, "entrev", null, null, null);
        assertEquals(List.of("Entrevista"), titulos(busca.items()));
        assertNull(busca.nextCursor());
    }

    @Test
    void cursorDeReuniaoDeOutraPessoaDa400() {
        long ana = novoUsuario("ana@teste.dev");
        long bia = novoUsuario("bia@teste.dev");
        reuniao(bia, "Da Bia", "2026-12-05T10:00:00Z");
        UUID daBia = jdbc.queryForObject("SELECT public_id FROM meeting WHERE owner_id = ?", UUID.class, bia);

        assertThrows(BadRequestException.class, () -> meetings.page(ana, null, null, 10, daBia.toString()));
    }
}

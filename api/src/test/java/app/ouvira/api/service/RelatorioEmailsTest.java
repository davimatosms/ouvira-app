package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import app.ouvira.api.model.AppUser;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Summary;
import app.ouvira.api.model.Task;
import app.ouvira.api.repository.AppUserRepository;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.SummaryRepository;
import app.ouvira.api.repository.TaskRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

/** Composição dos e-mails de recapitulação e do resumo da semana, descadastro e o envio de sexta. */
class RelatorioEmailsTest {

    EmailComposer composer = new EmailComposer("https://ouvira.app/", "ajuda@ouvira.app", "America/Sao_Paulo", "", true);

    @Test
    void recapitulacaoTemHtmlETextoComTudo() {
        MeetingRecap r = new MeetingRecap("Planejamento <Q1>", "https://ouvira.app/app/reuniao?id=7",
                "Falamos do **orçamento**.\n\n- Corte de 10%\n- Novo prazo",
                List.of("Manter a data"), List.of(new MeetingRecap.Task("Enviar a proposta", "Ana", "2026-12-11")),
                List.of("Quem aprova a verba?"));

        EmailMessage m = composer.meetingRecap("ana@x.com", r);

        assertThat(m.subject()).isEqualTo("Recapitulação: Planejamento <Q1>");
        assertThat(m.hasHtml()).isTrue();
        assertThat(m.html()).doesNotContain("{{").doesNotContain("<!--")
                .contains("Planejamento &lt;Q1&gt;")
                .contains("<strong>orçamento</strong>")
                .contains("<li style=\"margin:0 0 4px 0;font-size:15px;line-height:1.5;color:#0E1A2B;\">Corte de 10%</li>")
                .contains("Manter a data")
                .contains("Enviar a proposta - Ana (até 11/12/2026)")
                .contains("Quem aprova a verba?")
                .contains("href=\"https://ouvira.app/app/reuniao?id=7\"")
                .contains("https://ouvira.app/app/conta");
        assertThat(m.text()).doesNotContain("{{").doesNotContain("**")
                .contains("Falamos do orçamento.")
                .contains("- Corte de 10%")
                .contains("DECISÕES\n- Manter a data")
                .contains("TAREFAS\n- Enviar a proposta - Ana (até 11/12/2026)")
                .contains("PERGUNTAS EM ABERTO\n- Quem aprova a verba?")
                .contains("https://ouvira.app/app/reuniao?id=7");
        assertThat(m.html() + m.text()).doesNotContain("já foi apagado");
        assertThat(m.html()).contains("O áudio fica guardado na sua conta pelo prazo do seu plano");
        assertThat(m.text()).contains("O áudio fica guardado na sua conta pelo prazo do seu plano");
    }

    @Test
    void recapitulacaoSemDecisoesTarefasEPerguntas() {
        MeetingRecap r = new MeetingRecap("Daily", "https://ouvira.app/app/reuniao?id=7", "Tudo certo.",
                List.of(), List.of(), List.of());

        EmailMessage m = composer.meetingRecap("ana@x.com", r);

        assertThat(m.text()).contains("Nenhuma decisão registrada.").contains("Nenhuma tarefa registrada.")
                .doesNotContain("PERGUNTAS EM ABERTO");
        assertThat(m.html()).contains("Nenhuma decisão registrada.").doesNotContain("Perguntas em aberto");
    }

    @Test
    void resumoDaSemanaTemListasELinkDeDescadastro() {
        WeeklyDigest d = new WeeklyDigest("nesta semana",
                List.of(new WeeklyDigest.Meeting("Daily", "seg., 01/12", "https://ouvira.app/app/reuniao?id=1"),
                        new WeeklyDigest.Meeting("Cliente A&B", "qua., 03/12", "https://ouvira.app/app/reuniao?id=2")),
                List.of(new WeeklyDigest.Decision("Daily", "Manter a data")),
                List.of(new WeeklyDigest.Task("Fechar a documentação", "Ana", "2026-12-11", "Daily")),
                "https://ouvira.app/app", "https://api.ouvira.app/api/public/unsubscribe?token=abc.def");

        EmailMessage m = composer.weeklyDigest("ana@x.com", d);

        assertThat(m.subject()).isEqualTo("Sua semana na Ouvira: 2 reuniões");
        assertThat(m.html()).doesNotContain("{{").doesNotContain("<!--")
                .contains("Você teve 2 reuniões nesta semana.")
                .contains("Cliente A&amp;B")
                .contains("Manter a data (Daily)")
                .contains("Fechar a documentação - Ana (até 11/12/2026) (Daily)")
                .contains("href=\"https://api.ouvira.app/api/public/unsubscribe?token=abc.def\"");
        assertThat(m.text()).doesNotContain("{{")
                .contains("- seg., 01/12 - Daily (https://ouvira.app/app/reuniao?id=1)")
                .contains("DECISÕES\n- Manter a data (Daily)")
                .contains("https://api.ouvira.app/api/public/unsubscribe?token=abc.def");
    }

    @Test
    void tokenDeDescadastroVaiEVolta() {
        UnsubscribeTokens tokens = new UnsubscribeTokens("segredo-de-teste-com-mais-de-32-caracteres");
        String t = tokens.issue(42);
        assertThat(tokens.verify(t)).contains(42L);
        assertThat(tokens.verify(t + "x")).isEmpty();
        assertThat(tokens.verify("43." + t.substring(t.indexOf('.') + 1))).isEmpty();
        assertThat(tokens.verify("lixo")).isEmpty();
        assertThat(tokens.verify(null)).isEmpty();
        assertThat(new UnsubscribeTokens("outro-segredo-com-mais-de-32-caracteres-aqui").verify(t)).isEmpty();
    }

    // ---- envio de sexta ----

    AppUserRepository users = mock(AppUserRepository.class);
    MeetingRepository meetings = mock(MeetingRepository.class);
    SummaryRepository summaries = mock(SummaryRepository.class);
    TaskRepository tasks = mock(TaskRepository.class);
    EmailSender email = mock(EmailSender.class);
    UnsubscribeTokens tokens = new UnsubscribeTokens("segredo-de-teste-com-mais-de-32-caracteres");
    // sexta, 05/12/2026, 20:00 UTC = 17:00 em São Paulo
    Instant now = Instant.parse("2026-12-04T20:00:00Z");
    WeeklyDigestService service = new WeeklyDigestService(users, meetings, summaries, tasks, email, tokens,
            Clock.fixed(now, ZoneId.of("UTC")), "America/Sao_Paulo", "https://ouvira.app/", "https://api.ouvira.app/", true);

    private Meeting meeting(long id, long owner, String title, String day) {
        Meeting m = new Meeting(owner, title, "geral", "upload");
        ReflectionTestUtils.setField(m, "id", id);
        ReflectionTestUtils.setField(m, "createdAt", OffsetDateTime.parse(day + "T15:00:00-03:00"));
        return m;
    }

    @Test
    void enviaUmEmailPorUsuarioComAsReunioesDaSemana() {
        Meeting daily = meeting(1, 7, "Daily", "2026-12-01");
        when(meetings.findDoneBetween(any(), any())).thenReturn(List.of(daily, meeting(2, 7, null, "2026-12-03")));
        AppUser ana = new AppUser("ana@x.com");
        when(users.findById(7L)).thenReturn(Optional.of(ana));
        when(summaries.findAllById(any())).thenReturn(List.of(new Summary(1L, "R", List.of("Manter a data"), "m")));
        Task open = new Task(2L, "Ana", "Fechar a documentação", LocalDate.of(2026, 12, 11), null);
        Task done = new Task(1L, null, "Já feita", null, null);
        done.setDone(true);
        when(tasks.findByMeetingIdInOrderByIdAsc(any())).thenReturn(List.of(done, open));

        int sent = service.sendAll();

        assertThat(sent).isEqualTo(1);
        ArgumentCaptor<WeeklyDigest> d = ArgumentCaptor.forClass(WeeklyDigest.class);
        verify(email).sendWeeklyDigest(org.mockito.ArgumentMatchers.eq("ana@x.com"), d.capture());
        WeeklyDigest digest = d.getValue();
        assertThat(digest.meetings()).extracting(WeeklyDigest.Meeting::title).containsExactly("Daily", "Reunião sem título");
        assertThat(digest.meetings().get(0).dateLabel()).contains("01/12");
        assertThat(digest.meetings().get(0).link()).isEqualTo("https://ouvira.app/app/reuniao?id=" + daily.getPublicId());
        assertThat(digest.decisions()).containsExactly(new WeeklyDigest.Decision("Daily", "Manter a data"));
        assertThat(digest.openTasks()).extracting(WeeklyDigest.Task::text).containsExactly("Fechar a documentação");
        assertThat(digest.openTasks().get(0).meetingTitle()).isEqualTo("Reunião sem título");
        assertThat(digest.unsubscribeUrl()).startsWith("https://api.ouvira.app/api/public/unsubscribe?token=");
        assertThat(ana.getWeeklySentAt()).isEqualTo(now);
    }

    @Test
    void naoEnviaParaQuemDesligouOuJaRecebeuNaSemana() {
        when(meetings.findDoneBetween(any(), any())).thenReturn(List.of(
                meeting(1, 7, "A", "2026-12-01"), meeting(2, 8, "B", "2026-12-02")));
        AppUser off = new AppUser("off@x.com");
        off.setWeeklyEmail(false);
        AppUser recente = new AppUser("recente@x.com");
        recente.setWeeklySentAt(now.minusSeconds(3600));
        when(users.findById(7L)).thenReturn(Optional.of(off));
        when(users.findById(8L)).thenReturn(Optional.of(recente));

        assertThat(service.sendAll()).isZero();
        verifyNoInteractions(email);
    }

    @Test
    void falhaComUmUsuarioNaoImpedeOsDemais() {
        when(meetings.findDoneBetween(any(), any())).thenReturn(List.of(
                meeting(1, 7, "A", "2026-12-01"), meeting(2, 8, "B", "2026-12-02")));
        when(users.findById(7L)).thenReturn(Optional.of(new AppUser("a@x.com")));
        when(users.findById(8L)).thenReturn(Optional.of(new AppUser("b@x.com")));
        when(summaries.findAllById(any())).thenReturn(List.of());
        when(tasks.findByMeetingIdInOrderByIdAsc(any())).thenReturn(List.of());
        doThrow(new RuntimeException("smtp fora")).when(email).sendWeeklyDigest(org.mockito.ArgumentMatchers.eq("a@x.com"), any());

        assertThat(service.sendAll()).isEqualTo(1);
    }
}

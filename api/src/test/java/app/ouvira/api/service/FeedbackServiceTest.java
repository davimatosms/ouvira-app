package app.ouvira.api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.FeedbackRequest;
import app.ouvira.api.dto.FeedbackResponse;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Feedback;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.repository.FeedbackRepository;
import app.ouvira.api.repository.MeetingRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Pageable;

class FeedbackServiceTest {

    static final Instant NOW = Instant.parse("2026-12-02T12:00:00Z");

    FeedbackRepository repo = mock(FeedbackRepository.class);
    MeetingRepository meetings = mock(MeetingRepository.class);
    app.ouvira.api.repository.AppUserRepository users = mock(app.ouvira.api.repository.AppUserRepository.class);
    FeedbackService service = new FeedbackService(repo, meetings, users, new PublicIds(meetings, null, null, null, null, null, null, null, null, null), Clock.fixed(NOW, ZoneOffset.UTC));

    FeedbackServiceTest() {
        when(repo.save(any(Feedback.class))).thenAnswer(i -> InviteServiceTest.withId(i.getArgument(0), 1L));
    }

    @Test
    void guardaTextoAparadoNotaEContexto() {
        app.ouvira.api.support.IdsDeTeste.traduz(meetings, m -> m::findIdByPublicId);
        Meeting daily = new Meeting(1L, "Daily", "daily", "upload");
        when(meetings.findByIdAndOwnerId(3L, 1L)).thenReturn(Optional.of(daily));

        FeedbackResponse r = service.create(1L, new FeedbackRequest("  Gostei muito  ", 5, app.ouvira.api.support.IdsDeTeste.u(3), " meeting "));

        assertThat(r.text()).isEqualTo("Gostei muito");
        assertThat(r.rating()).isEqualTo(5);
        assertThat(r.meetingId()).isEqualTo(daily.getPublicId());
        assertThat(r.context()).isEqualTo("meeting");
        assertThat(r.createdAt()).isEqualTo(NOW);
    }

    @Test
    void reuniaoDeOutroUsuarioDa404() {
        when(meetings.findByIdAndOwnerId(3L, 1L)).thenReturn(Optional.empty());
        app.ouvira.api.support.IdsDeTeste.traduz(meetings, m -> m::findIdByPublicId);
        assertThatThrownBy(() -> service.create(1L, new FeedbackRequest("oi", null, app.ouvira.api.support.IdsDeTeste.u(3), null)))
                .isInstanceOf(NotFoundException.class);
        verify(repo, never()).save(any());
    }

    @Test
    void semReuniaoESemNotaFuncionaEContextoVazioViraNulo() {
        FeedbackResponse r = service.create(1L, new FeedbackRequest("oi", null, null, "  "));
        assertThat(r.rating()).isNull();
        assertThat(r.context()).isNull();
        verifyNoInteractions(meetings);
    }

    @Test
    void soNotaGuardaTextoNulo() {
        FeedbackResponse r = service.create(1L, new FeedbackRequest("  ", 4, null, "/app/agenda/"));
        assertThat(r.text()).isNull();
        assertThat(r.rating()).isEqualTo(4);
    }

    @Test
    void perguntaAbreUmaVezENuncaParaQuemJaRespondeu() {
        when(users.claimFeedbackPrompt(1L, NOW)).thenReturn(1, 0);
        assertThat(service.claimPrompt(1L).show()).isTrue();
        assertThat(service.claimPrompt(1L).show()).isFalse();

        when(users.claimFeedbackPrompt(2L, NOW)).thenReturn(1);
        when(repo.existsByUserId(2L)).thenReturn(true);
        assertThat(service.claimPrompt(2L).show()).isFalse();
    }

    @Test
    void listagemDoAdminLimitaEntre1E500() {
        when(repo.latestWithEmail(any())).thenReturn(List.of());
        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);

        service.latest(null);
        service.latest(10_000);
        service.latest(0);

        verify(repo, times(3)).latestWithEmail(page.capture());
        assertThat(page.getAllValues()).extracting(Pageable::getPageSize).containsExactly(100, 500, 1);
    }

    @Test
    void listagemDoAdminTrazEmail() {
        Feedback f = InviteServiceTest.withId(new Feedback(7L, null, "texto", 4, null, NOW), 2L);
        when(repo.latestWithEmail(any())).thenReturn(List.<Object[]>of(new Object[] {f, "ana@x.com"}));
        assertThat(service.latest(5)).singleElement().satisfies(a -> {
            assertThat(a.userEmail()).isEqualTo("ana@x.com");
            assertThat(a.userId()).isEqualTo(7L);
            assertThat(a.rating()).isEqualTo(4);
        });
    }

    @Test
    void exportacaoTrazOsFeedbacksDaPessoa() {
        when(repo.findByUserIdOrderByCreatedAtAsc(1L))
                .thenReturn(List.of(InviteServiceTest.withId(new Feedback(1L, 3L, "Gostei", 5, "/app/", NOW), 1L)));

        assertThat(service.mine(1L)).singleElement().satisfies(f -> {
            assertThat(f.text()).isEqualTo("Gostei");
            assertThat(f.rating()).isEqualTo(5);
            assertThat(f.context()).isEqualTo("/app/");
            assertThat(f.createdAt()).isEqualTo(NOW);
            assertThat(f.meetingId()).isNull();
        });
    }
}

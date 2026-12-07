package app.ouvira.api.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import app.ouvira.api.dto.McpTokenResponse;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.McpToken;
import app.ouvira.api.repository.McpTokenRepository;
import java.time.Clock;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class McpTokenServiceTest {

    McpTokenRepository repo = mock(McpTokenRepository.class);
    McpTokenService service;

    @BeforeEach
    void setUp() {
        service = new McpTokenService(repo, Clock.systemUTC(), "https://api.ouvira.app/");
        when(repo.save(any(McpToken.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void criaTokenMostradoUmaVezEGuardaSoOHash() {
        McpTokenResponse r = service.create(1L, " Claude ");

        assertTrue(r.token().startsWith("ouv_"));
        assertTrue(r.token().length() > 40);
        assertEquals("Claude", r.name());
        ArgumentCaptor<McpToken> saved = ArgumentCaptor.forClass(McpToken.class);
        verify(repo).save(saved.capture());
        assertEquals(McpTokenService.hash(r.token()), saved.getValue().getTokenHash());
        assertNotEquals(r.token(), saved.getValue().getTokenHash());
        assertEquals(r.token().substring(0, 8), saved.getValue().getPrefix());
        assertNull(service.info(1L).tokens().stream().findFirst().map(McpTokenResponse::token).orElse(null));
        assertEquals("https://api.ouvira.app/mcp", service.info(1L).serverUrl());
    }

    @Test
    void autenticaPeloHashEIgnoraTokenQueNaoComecaComOuv() {
        McpToken t = new McpToken(7L, "x", McpTokenService.hash("ouv_abc"), "ouv_abc");
        when(repo.findByTokenHashAndRevokedAtIsNull(McpTokenService.hash("ouv_abc"))).thenReturn(Optional.of(t));

        assertEquals(Optional.of(7L), service.authenticate("ouv_abc"));
        assertNotNull(t.getLastUsedAt());
        assertTrue(service.authenticate("ouv_outro").isEmpty());
        assertTrue(service.authenticate("eyJhbGciOi").isEmpty());
        assertTrue(service.authenticate(null).isEmpty());
        verify(repo, times(2)).findByTokenHashAndRevokedAtIsNull(any());
    }

    @Test
    void revogarMarcaORevogadoESoOFazParaODono() {
        McpToken t = new McpToken(7L, "x", "h", "ouv_");
        when(repo.findByIdAndOwnerId(3L, 7L)).thenReturn(Optional.of(t));
        when(repo.findByIdAndOwnerId(3L, 8L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.revoke(8L, 3L));
        service.revoke(7L, 3L);
        assertTrue(t.isRevoked());
        assertThrows(NotFoundException.class, () -> service.revoke(7L, 3L));
    }
}

package app.ouvira.bot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** O laço que busca reuniões, com fontes falsas: sem rede, sem navegador e sem esperar o intervalo real. */
@Timeout(10)
class ClaimLoopTest {

    private static final Duration INTERVALO = Duration.ofSeconds(10);

    /** Sem limite próprio: quem segura o número de sessões é o laço, não o pool. */
    private final ExecutorService pool = Executors.newCachedThreadPool();

    @AfterEach
    void fechaPool() throws InterruptedException {
        pool.shutdownNow();
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));
    }

    private static ApiClient.Claim reuniao(long id) {
        return new ApiClient.Claim(id, "MEET", "https://meet.google.com/abc-defg-hij", "Ouvira Notetaker", "Reunião " + id, 60, 5);
    }

    /**
     * Espera falsa: a cada volta do laço roda {@code aCadaVolta}, para o laço (como uma interrupção) quando
     * {@code parar} vira verdade e dá 1 ms para as sessões andarem. Falha se o laço girar demais.
     */
    private static ClaimLoop.Sleeper espera(AtomicInteger voltas, Runnable aCadaVolta, BooleanSupplier parar) {
        return espera(voltas, aCadaVolta, parar, new ArrayList<>());
    }

    /** Como a de cima, guardando cada intervalo pedido em {@code intervalos}. */
    private static ClaimLoop.Sleeper espera(AtomicInteger voltas, Runnable aCadaVolta, BooleanSupplier parar, List<Duration> intervalos) {
        return d -> {
            intervalos.add(d);
            if (voltas.incrementAndGet() > 5_000) throw new AssertionError("o laço não chegou ao fim esperado");
            aCadaVolta.run();
            if (parar.getAsBoolean()) throw new InterruptedException("fim do teste");
            Thread.sleep(1);
        };
    }

    @Test
    void comLimite2ECincoReunioesNuncaRodaMaisDe2() throws Exception {
        var fila = new ArrayDeque<>(List.of(reuniao(1), reuniao(2), reuniao(3), reuniao(4), reuniao(5)));
        var perguntas = new AtomicInteger();
        Callable<Optional<ApiClient.Claim>> fonte = () -> {
            perguntas.incrementAndGet();
            return Optional.ofNullable(fila.poll());
        };
        var rodando = new AtomicInteger();
        var maximo = new AtomicInteger();
        var libera = new CountDownLatch(1);
        var fim = new CountDownLatch(5);
        List<Long> rodadas = Collections.synchronizedList(new ArrayList<>());
        Consumer<ApiClient.Claim> sessao = c -> {
            maximo.accumulateAndGet(rodando.incrementAndGet(), Math::max);
            try {
                libera.await();
                rodadas.add(c.sessionId());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                rodando.decrementAndGet();
                fim.countDown();
            }
        };
        var loop = new AtomicReference<ClaimLoop>();
        var voltas = new AtomicInteger();
        var perguntasComDuasRodando = new AtomicInteger(-1);
        Runnable aCadaVolta = () -> {
            // As duas primeiras sessões seguram as vagas até o teste soltar: nesse tempo o laço não pergunta à API.
            if (libera.getCount() == 1 && voltas.get() >= 20 && rodando.get() == 2) {
                perguntasComDuasRodando.set(perguntas.get());
                assertEquals(0, loop.get().freeSlots());
                libera.countDown();
            }
        };
        loop.set(new ClaimLoop(fonte, sessao, 2, INTERVALO, pool,
                espera(voltas, aCadaVolta, () -> fim.getCount() == 0 && loop.get().freeSlots() == 2)));

        assertThrows(InterruptedException.class, loop.get()::run);

        assertEquals(2, maximo.get(), "nunca mais de 2 sessões juntas, e chegou a 2");
        assertEquals(2, perguntasComDuasRodando.get(), "sem vaga livre, o laço não pergunta à API");
        assertEquals(List.of(1L, 2L, 3L, 4L, 5L), rodadas.stream().sorted().toList());
        assertTrue(fila.isEmpty());
        assertEquals(2, loop.get().freeSlots());
    }

    @Test
    void devolveAVagaQuandoAFonteLanca() throws Exception {
        var perguntas = new AtomicInteger();
        Callable<Optional<ApiClient.Claim>> fonte = () -> {
            perguntas.incrementAndGet();
            throw new IOException("API fora do ar");
        };
        var loop = umaVaga(fonte, c -> { throw new AssertionError("não devia rodar sessão"); }, () -> perguntas.get() == 5);

        assertThrows(InterruptedException.class, loop::run);

        assertEquals(5, perguntas.get(), "pergunta de novo a cada volta: a vaga voltou");
        assertEquals(1, loop.freeSlots());
    }

    @Test
    void devolveAVagaQuandoNaoHaReuniao() throws Exception {
        var perguntas = new AtomicInteger();
        Callable<Optional<ApiClient.Claim>> fonte = () -> {
            perguntas.incrementAndGet();
            return Optional.empty();
        };
        var loop = umaVaga(fonte, c -> { throw new AssertionError("não devia rodar sessão"); }, () -> perguntas.get() == 5);

        assertThrows(InterruptedException.class, loop::run);

        assertEquals(5, perguntas.get());
        assertEquals(1, loop.freeSlots());
    }

    @Test
    void devolveAVagaQuandoASessaoLanca() throws Exception {
        var ids = new AtomicInteger();
        Callable<Optional<ApiClient.Claim>> fonte = () -> Optional.of(reuniao(ids.incrementAndGet()));
        var caidas = new AtomicInteger();
        var loop = umaVaga(fonte, c -> {
            caidas.incrementAndGet();
            throw new IllegalStateException("o navegador fechou");
        }, () -> caidas.get() >= 3);

        assertThrows(InterruptedException.class, loop::run);

        assertTrue(caidas.get() >= 3, "com 1 vaga, só roda a 2ª sessão se a 1ª devolveu a vaga ao cair");
        pool.shutdown();
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));
        assertEquals(1, loop.freeSlots());
    }

    private ClaimLoop umaVaga(Callable<Optional<ApiClient.Claim>> fonte, Consumer<ApiClient.Claim> sessao, BooleanSupplier parar) {
        return new ClaimLoop(fonte, sessao, 1, INTERVALO, pool, espera(new AtomicInteger(), () -> {}, parar));
    }

    @Test
    void comAApiForaEsperaODobroACadaFalhaAteOTeto() throws Exception {
        List<Duration> intervalos = new ArrayList<>();
        var perguntas = new AtomicInteger();
        var loop = new ClaimLoop(() -> {
            perguntas.incrementAndGet();
            throw new IOException("API fora do ar");
        }, c -> {}, 1, Duration.ofSeconds(5), pool, espera(new AtomicInteger(), () -> {}, () -> perguntas.get() == 7, intervalos));

        assertThrows(InterruptedException.class, loop::run);

        assertEquals(List.of(10L, 20L, 40L, 60L, 60L, 60L, 60L), intervalos.stream().map(Duration::toSeconds).toList());
        assertEquals(7, loop.failures());
    }

    @Test
    void umaRespostaDaApiVoltaAoIntervaloNormal() throws Exception {
        List<Duration> intervalos = new ArrayList<>();
        var perguntas = new AtomicInteger();
        var loop = new ClaimLoop(() -> {
            if (perguntas.incrementAndGet() <= 3) throw new IOException("API fora do ar");
            return Optional.empty();
        }, c -> {}, 1, Duration.ofSeconds(5), pool, espera(new AtomicInteger(), () -> {}, () -> perguntas.get() == 5, intervalos));

        assertThrows(InterruptedException.class, loop::run);

        assertEquals(List.of(10L, 20L, 40L, 5L, 5L), intervalos.stream().map(Duration::toSeconds).toList());
        assertEquals(0, loop.failures());
    }

    @Test
    void semReuniaoNaoAumentaOIntervalo() throws Exception {
        List<Duration> intervalos = new ArrayList<>();
        var perguntas = new AtomicInteger();
        var loop = new ClaimLoop(() -> {
            perguntas.incrementAndGet();
            return Optional.empty();
        }, c -> {}, 1, INTERVALO, pool, espera(new AtomicInteger(), () -> {}, () -> perguntas.get() == 5, intervalos));

        assertThrows(InterruptedException.class, loop::run);

        assertEquals(List.of(INTERVALO, INTERVALO, INTERVALO, INTERVALO, INTERVALO), intervalos);
    }

    @Test
    void intervaloMaiorQueOTetoNaoDiminuiComFalhas() throws Exception {
        List<Duration> intervalos = new ArrayList<>();
        var perguntas = new AtomicInteger();
        var loop = new ClaimLoop(() -> {
            perguntas.incrementAndGet();
            throw new IOException("API fora do ar");
        }, c -> {}, 1, Duration.ofSeconds(90), pool, espera(new AtomicInteger(), () -> {}, () -> perguntas.get() == 2, intervalos));

        assertThrows(InterruptedException.class, loop::run);

        assertEquals(List.of(Duration.ofSeconds(90), Duration.ofSeconds(90)), intervalos);
    }

    @Test
    void terminaQuandoAThreadEInterrompida() throws Exception {
        var perguntou = new CountDownLatch(1);
        Callable<Optional<ApiClient.Claim>> fonte = () -> {
            perguntou.countDown();
            return Optional.empty();
        };
        // Espera de verdade, de uma hora: só a interrupção tira o laço dela.
        var loop = new ClaimLoop(fonte, c -> {}, 1, Duration.ofHours(1), pool, d -> Thread.sleep(d.toMillis()));
        var saida = new AtomicReference<Throwable>();
        var thread = new Thread(() -> {
            try {
                loop.run();
            } catch (Throwable t) {
                saida.set(t);
            }
        });
        thread.start();
        assertTrue(perguntou.await(5, TimeUnit.SECONDS));

        thread.interrupt();
        thread.join(5_000);

        assertFalse(thread.isAlive());
        assertInstanceOf(InterruptedException.class, saida.get());
    }

    @Test
    void interrompidaAntesDeComecarNemPerguntaAApi() throws Exception {
        var perguntas = new AtomicInteger();
        var loop = new ClaimLoop(() -> {
            perguntas.incrementAndGet();
            return Optional.empty();
        }, c -> {}, 1, INTERVALO, pool, d -> { throw new AssertionError("não devia esperar"); });

        Thread.currentThread().interrupt();
        try {
            loop.run();
        } finally {
            assertTrue(Thread.interrupted());
        }

        assertEquals(0, perguntas.get());
    }

    @Test
    void sinalDeVidaSoQuandoAApiResponde() throws Exception {
        var perguntas = new AtomicInteger();
        var sinais = new AtomicInteger();
        var loop = new ClaimLoop(() -> {
            if (perguntas.incrementAndGet() <= 2) throw new IOException("API fora do ar");
            return Optional.empty();
        }, c -> {}, 1, Duration.ofSeconds(5), pool, espera(new AtomicInteger(), () -> {}, () -> perguntas.get() == 5),
                sinais::incrementAndGet);

        assertThrows(InterruptedException.class, loop::run);

        assertEquals(3, sinais.get(), "duas falhas sem sinal, três respostas com sinal");
    }

    @Test
    void comAsVagasCheiasContinuaDandoSinalDeVida() throws Exception {
        var libera = new CountDownLatch(1);
        var sinais = new AtomicInteger();
        var perguntas = new AtomicInteger();
        var voltas = new AtomicInteger();
        var loop = new ClaimLoop(() -> {
            perguntas.incrementAndGet();
            return Optional.of(reuniao(1));
        }, c -> {
            try {
                libera.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, 1, INTERVALO, pool, espera(voltas, () -> {}, () -> voltas.get() == 10), sinais::incrementAndGet);

        assertThrows(InterruptedException.class, loop::run);
        libera.countDown();

        assertEquals(1, perguntas.get(), "com a vaga ocupada, não pergunta de novo");
        assertTrue(sinais.get() >= 9, "uma resposta e um sinal por volta com a vaga ocupada (veio " + sinais.get() + ")");
    }
}

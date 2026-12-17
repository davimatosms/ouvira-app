package app.ouvira.bot;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** O desligamento do robô: interrompe as sessões e espera elas terminarem, com prazo. */
@Timeout(10)
class MainTest {

    @Test
    void desligamentoInterrompeAsSessoesEEsperaElasTerminarem() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        var rodando = new CountDownLatch(1);
        var terminouDireito = new AtomicBoolean();
        pool.submit(() -> {
            rodando.countDown();
            try {
                Thread.sleep(60_000);   // a sessão gravando
            } catch (InterruptedException e) {
                try {
                    Thread.sleep(200);   // sair da chamada e enviar o áudio levam um tempo
                } catch (InterruptedException ignored) {
                    return;
                }
                terminouDireito.set(true);
            }
        });
        assertTrue(rodando.await(5, TimeUnit.SECONDS));

        assertTrue(Main.stopSessions(pool, Duration.ofSeconds(5)));

        assertTrue(terminouDireito.get(), "a sessão teve tempo de terminar depois da interrupção");
    }

    @Test
    void desligamentoNaoEsperaMaisQueOPrazo() throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        var rodando = new CountDownLatch(1);
        var solta = new CountDownLatch(1);
        pool.submit(() -> {
            rodando.countDown();
            while (true) {
                try {
                    if (solta.await(10, TimeUnit.SECONDS)) return;   // ignora a interrupção, como uma sessão travada
                } catch (InterruptedException ignored) {
                    // continua
                }
            }
        });
        assertTrue(rodando.await(5, TimeUnit.SECONDS));
        long inicio = System.nanoTime();

        assertFalse(Main.stopSessions(pool, Duration.ofMillis(200)));

        assertTrue(Duration.ofNanos(System.nanoTime() - inicio).compareTo(Duration.ofSeconds(2)) < 0);
        solta.countDown();
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));
    }
}

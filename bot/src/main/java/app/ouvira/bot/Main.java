package app.ouvira.bot;

import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ouvira Notetaker. Pergunta à API, de tempos em tempos, se há reunião para entrar ({@code POST /claim}); a API
 * é quem decide a ordem e o limite de robôs ao mesmo tempo. Cada sessão roda numa thread própria, com o seu
 * Chromium, o seu sink de áudio e o seu ffmpeg.
 */
public final class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    private Main() {}

    public static void main(String[] args) throws Exception {
        BotConfig config = BotConfig.fromEnv(System.getenv());
        if (config.trial()) {
            System.exit(runTrial(config));
            return;
        }
        ApiClient api = new ApiClient(config.apiUrl(), config.apiToken());
        BotRunner runner = new BotRunner(config, api);
        Semaphore slots = new Semaphore(config.maxConcurrent());
        ExecutorService pool = Executors.newFixedThreadPool(config.maxConcurrent());
        Runtime.getRuntime().addShutdownHook(new Thread(pool::shutdownNow));
        log.info("Ouvira Notetaker no ar: API {}, até {} robôs ao mesmo tempo", config.apiUrl(), config.maxConcurrent());

        while (!Thread.currentThread().isInterrupted()) {
            if (slots.tryAcquire()) {
                boolean started = false;
                try {
                    var claim = api.claim();
                    if (claim.isPresent()) {
                        started = true;
                        pool.submit(() -> {
                            try {
                                runner.run(claim.get());
                            } catch (RuntimeException e) {
                                log.error("Sessão {} caiu", claim.get().sessionId(), e);
                            } finally {
                                slots.release();
                            }
                        });
                    }
                } catch (Exception e) {
                    log.warn("Não consegui falar com a API: {}", e.getMessage());
                } finally {
                    if (!started) slots.release();
                }
            }
            sleep(config.pollEvery());
        }
    }

    /** Quem recebe o que a sessão informa: no ensaio, só o log (a {@link ApiClient} nem é criada). */
    static SessionBackend backendFor(BotConfig config) {
        return config.trial() ? new TrialBackend() : new ApiClient(config.apiUrl(), config.apiToken());
    }

    /** Modo de ensaio: uma sessão só, no link de BOT_TRIAL_URL, sem API. Devolve o código de saída do processo. */
    static int runTrial(BotConfig config) {
        ApiClient.Claim claim;
        try {
            claim = Trial.claim(config, System.currentTimeMillis() / 1000);
        } catch (IllegalArgumentException e) {
            log.error(e.getMessage());
            return 2;
        }
        if (claim.platform().equals("ZOOM")) {
            log.error("Ensaio: o robô ainda não entra no Zoom (precisa de token OBF e revisão do app no Zoom Marketplace). "
                    + "Teste com um link do Google Meet ou do Microsoft Teams.");
            return 2;
        }
        log.info("Ensaio do robô: {} em {}, grava até {} s depois de admitido, espera a admissão por até {} min. Nada vai para a API.",
                claim.platform(), claim.meetingUrl(), config.trialRecording().toSeconds(), config.trialAdmitTimeout().toMinutes());
        log.info("Ensaio: áudio em {}, screenshots em {}", config.workDir(), config.debugDir());
        new BotRunner(config, backendFor(config)).run(claim, config.trialRecording(), config.trialAdmitTimeout());
        log.info("Ensaio: fase SAIU. Confira os screenshots em {} e o áudio em {}", config.debugDir(), config.workDir());
        return 0;
    }

    private static void sleep(Duration d) throws InterruptedException {
        Thread.sleep(d.toMillis());
    }
}

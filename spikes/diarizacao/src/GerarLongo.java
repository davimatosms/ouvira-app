import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;

/**
 * Gera uma reunião sintética longa com `say` (macOS) para medir desempenho.
 * Uso: GerarLongo <minutos> <dir> [voz...]
 * Grava <dir>/reuniao.wav (16 kHz mono) e <dir>/gabarito.tsv. Frases montadas de fragmentos aleatórios,
 * velocidade da voz variando, pausas de 0,2 a 1,2 s e ruído de fundo leve (sem silêncio digital).
 * Para cortes menores, use Cortar (prefixo do mesmo áudio).
 */
public class GerarLongo {
    static final String[] INICIO = {"Então,", "Olha,", "Bom,", "Pessoal,", "Na verdade,", "Pelo que eu vi,", "Só pra lembrar,",
        "Eu acho que", "Sinceramente,", "Concordo, e", "Discordo um pouco, porque", "Uma dúvida:", "Antes de seguir,"};
    static final String[] SUJEITO = {"o time de backend", "a equipe de design", "o cliente", "o financeiro", "a diretoria",
        "o pessoal do suporte", "a gente", "o fornecedor", "o jurídico", "o time de dados"};
    static final String[] VERBO = {"precisa revisar", "ainda não fechou", "vai apresentar", "pediu para adiar", "quer priorizar",
        "está testando", "aprovou", "esqueceu de mandar", "vai cuidar de", "tem dúvidas sobre"};
    static final String[] OBJETO = {"o relatório trimestral", "a migração do banco de dados", "o contrato novo", "a campanha de dezembro",
        "o orçamento do ano que vem", "a integração com o sistema de pagamentos", "o painel de indicadores", "a pesquisa com usuários",
        "o treinamento da equipe", "a nova versão do aplicativo", "o plano de contratação", "o processo de onboarding"};
    static final String[] FIM = {"até sexta-feira.", "antes da próxima reunião.", "e isso me preocupa.", "o que é ótimo.",
        "mas o prazo está apertado.", "e eu fico responsável por acompanhar.", "e precisamos decidir hoje.", "sem custo adicional.",
        "se ninguém tiver objeção.", "e depois a gente revisa os números."};
    static final String[] CURTA = {"Ok.", "Beleza.", "Fechado.", "Certo.", "Combinado.", "Pode ser.", "Sim, sim.", "Exato.", "Hum, entendi."};

    public static void main(String[] a) throws Exception {
        double alvo = Double.parseDouble(a[0]) * 60;
        Path dir = Path.of(a[1]); Files.createDirectories(dir);
        String[] vozes = a.length > 2 ? Arrays.copyOfRange(a, 2, a.length)
            : new String[]{"Luciana", "Grandpa (Português (Brasil))", "Flo (Português (Brasil))", "Rocko (Português (Brasil))"};
        Random r = new Random(42);
        Path tmp = Files.createTempDirectory("glongo");
        ByteArrayOutputStream pcm = new ByteArrayOutputStream();
        StringBuilder gab = new StringBuilder();
        double t = 0; int n = 0, ant = -1;
        while (t < alvo) {
            int v; do { v = r.nextInt(vozes.length); } while (v == ant && r.nextDouble() < 0.85);
            ant = v;
            String txt;
            if (r.nextDouble() < 0.15) txt = pick(r, CURTA);
            else {
                StringBuilder sb = new StringBuilder();
                int k = 1 + r.nextInt(3);
                for (int i = 0; i < k; i++) sb.append(pick(r, INICIO)).append(' ').append(pick(r, SUJEITO)).append(' ')
                    .append(pick(r, VERBO)).append(' ').append(pick(r, OBJETO)).append(' ').append(pick(r, FIM)).append(' ');
                txt = sb.toString().trim();
            }
            Path aiff = tmp.resolve("f.aiff"), wav = tmp.resolve("f.wav");
            GerarAudio.run("say", "-v", vozes[v], "-r", String.valueOf(165 + r.nextInt(40)), "-o", aiff.toString(), txt);
            GerarAudio.run("afconvert", "-f", "WAVE", "-d", "LEI16@16000", "-c", "1", aiff.toString(), wav.toString());
            byte[] d = GerarAudio.dataChunk(Files.readAllBytes(wav));
            double dur = d.length / 2 / 16000.0;
            gab.append(String.format(Locale.ROOT, "%.3f\t%.3f\tSPK_%c%n", t, t + dur, (char) ('A' + v)));
            pcm.write(d); t += dur; n++;
            int pausa = (int) ((0.2 + r.nextDouble()) * 16000);
            pcm.write(new byte[pausa * 2]); t += pausa / 16000.0;
        }
        byte[] d = pcm.toByteArray();
        ByteBuffer s = ByteBuffer.wrap(d).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i + 1 < d.length; i += 2) {                 // ruído de fundo ~ -60 dBFS
            int x = s.getShort(i) + (int) Math.round(r.nextGaussian() * 30);
            s.putShort(i, (short) Math.max(-32768, Math.min(32767, x)));
        }
        escrever(dir.resolve("reuniao.wav"), d);
        Files.writeString(dir.resolve("gabarito.tsv"), gab.toString());
        System.out.printf("Gerado: %.1f s, %d falas, %d vozes%n", t, n, vozes.length);
    }

    static String pick(Random r, String[] xs) { return xs[r.nextInt(xs.length)]; }

    static void escrever(Path p, byte[] d) throws IOException {
        ByteBuffer h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        h.put("RIFF".getBytes()).putInt(36 + d.length).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1)
         .putInt(16000).putInt(32000).putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(d.length);
        try (OutputStream o = Files.newOutputStream(p)) { o.write(h.array()); o.write(d); }
    }
}

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;

/** Gera reuniao sintetica com `say` (macOS) e grava audio/reuniao.wav + audio/gabarito.tsv. */
public class GerarAudio {
    static final String[][] FALAS = {
        {"Luciana", "Bom dia a todos. Vamos começar a reunião de planejamento da próxima sprint, e eu queria falar primeiro sobre o prazo de entrega do módulo de relatórios."},
        {"Eddy (Português (Brasil))", "Bom dia. Pelo que eu vi, o prazo está apertado. A equipe de backend ainda precisa terminar a integração com o banco de dados antes de a gente liberar qualquer coisa."},
        {"Reed (Português (Brasil))", "Concordo com o Eddy. Além disso, os testes automatizados ainda não cobrem os casos de erro, e isso me preocupa bastante."},
        {"Luciana", "Entendi. Então qual seria um prazo realista para vocês dois?"},
        {"Eddy (Português (Brasil))", "Eu diria que duas semanas, se ninguém for removido do projeto."},
        {"Luciana", "Ok."},
        {"Reed (Português (Brasil))", "Para os testes eu preciso de mais três dias depois disso, então a entrega final fica para o dia vinte e cinco."},
        {"Luciana", "Perfeito. Vou registrar que a entrega fica para o dia vinte e cinco. Alguém tem objeção?"},
        {"Eddy (Português (Brasil))", "Beleza."},
        {"Reed (Português (Brasil))", "Nenhuma objeção. Só queria lembrar que precisamos avisar o cliente sobre a mudança de data, porque ele esperava receber tudo na semana que vem."},
        {"Luciana", "Eu cuido disso hoje mesmo. Vou mandar um e-mail explicando o motivo e propondo uma reunião rápida na quinta-feira."},
        {"Eddy (Português (Brasil))", "Ótimo. Outro ponto: precisamos decidir se vamos usar a nova biblioteca de gráficos ou continuar com a antiga. A nova é mais rápida, mas a documentação ainda é fraca."},
        {"Reed (Português (Brasil))", "Eu prefiro continuar com a antiga nesta sprint, e avaliar a nova depois que o relatório estiver pronto."},
        {"Luciana", "Faz sentido. Fica decidido então: mantemos a biblioteca antiga agora e reavaliamos na próxima sprint."},
        {"Eddy (Português (Brasil))", "Fechado."},
        {"Reed (Português (Brasil))", "Mais alguma coisa? Senão eu volto para os testes."},
        {"Luciana", "Era só isso. Obrigada a todos, e até a próxima reunião."},
        {"Eddy (Português (Brasil))", "Valeu, até mais."},
    };

    public static void main(String[] a) throws Exception {
        // uso: GerarAudio [vozA vozB vozC] [dir]
        String[] orig = {"Luciana","Eddy (Português (Brasil))","Reed (Português (Brasil))"};
        String[] novas = a.length >= 3 ? a : orig;
        for (String[] f : FALAS) for (int k = 0; k < 3; k++) if (f[0].equals(orig[k])) { f[0] = novas[k]; break; }
        orig = novas;
        Path dir = Path.of(a.length >= 4 ? a[3] : "audio"); Files.createDirectories(dir);
        Map<String,String> nome = Map.of(orig[0],"SPK_A",orig[1],"SPK_B",orig[2],"SPK_C");
        ByteArrayOutputStream pcm = new ByteArrayOutputStream();
        StringBuilder gab = new StringBuilder();
        Random r = new Random(7);
        double t = 0;
        for (int i = 0; i < FALAS.length; i++) {
            Path aiff = dir.resolve("f" + i + ".aiff"), wav = dir.resolve("f" + i + ".wav");
            run("say", "-v", FALAS[i][0], "-o", aiff.toString(), FALAS[i][1]);
            run("afconvert", "-f", "WAVE", "-d", "LEI16@16000", "-c", "1", aiff.toString(), wav.toString());
            byte[] d = dataChunk(Files.readAllBytes(wav));
            double dur = d.length / 2 / 16000.0;
            gab.append(String.format(Locale.ROOT, "%.3f\t%.3f\t%s%n", t, t + dur, nome.get(FALAS[i][0])));
            pcm.write(d);
            t += dur;
            double pausa = 0.25 + r.nextDouble() * 0.5; // 0.25-0.75 s
            pcm.write(new byte[(int) (pausa * 16000) * 2]);
            t += (int) (pausa * 16000) / 16000.0;
            Files.delete(aiff); Files.delete(wav);
        }
        byte[] d = pcm.toByteArray();
        ByteBuffer h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        h.put("RIFF".getBytes()).putInt(36 + d.length).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1)
         .putInt(16000).putInt(32000).putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(d.length);
        try (OutputStream o = Files.newOutputStream(dir.resolve("reuniao.wav"))) { o.write(h.array()); o.write(d); }
        Files.writeString(dir.resolve("gabarito.tsv"), gab.toString());
        System.out.printf("Gerado: %.1f s, %d falas%n", t, FALAS.length);
    }

    static void run(String... c) throws Exception {
        Process p = new ProcessBuilder(c).inheritIO().start();
        if (p.waitFor() != 0) throw new RuntimeException(String.join(" ", c));
    }

    static byte[] dataChunk(byte[] w) {
        ByteBuffer b = ByteBuffer.wrap(w).order(ByteOrder.LITTLE_ENDIAN);
        int p = 12;
        while (p + 8 <= w.length) {
            String id = new String(w, p, 4);
            int sz = b.getInt(p + 4);
            if (id.equals("data")) return Arrays.copyOfRange(w, p + 8, Math.min(w.length, p + 8 + sz));
            p += 8 + sz + (sz & 1);
        }
        throw new IllegalStateException("sem chunk data");
    }
}

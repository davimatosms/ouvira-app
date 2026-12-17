package app.ouvira.bot.platform;

import static org.junit.jupiter.api.Assertions.*;

import app.ouvira.bot.platform.MeetingBot.PageState;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * O que o Meet e o Teams leem da tela do mesmo jeito: estado na chamada, contagem de pessoas e chat. Cada
 * plataforma estende esta classe com os seus seletores e testa os próprios textos. Página falsa, sem navegador.
 */
abstract class LeituraDaTelaTest {

    final FakePage fake = new FakePage();
    private final MeetingBot bot;
    private final String sair;
    private final String pessoas;
    private final String campoDoChat;
    private final String botaoDoChat;
    private final String mensagens;

    LeituraDaTelaTest(MeetingBot bot, String sair, String pessoas, String campoDoChat, String botaoDoChat, String mensagens) {
        this.bot = bot;
        this.sair = sair;
        this.pessoas = pessoas;
        this.campoDoChat = campoDoChat;
        this.botaoDoChat = botaoDoChat;
        this.mensagens = mensagens;
    }

    /** Um texto da sala de espera dessa plataforma. */
    abstract String textoDaSalaDeEspera();

    /** O seletor de cada pessoa no painel de pessoas dessa plataforma. */
    abstract String itensDePessoas();

    @Test
    void comOPainelAbertoLeOsNomesSemORoboESemOsParenteses() {
        fake.visible.add(itensDePessoas());
        fake.visible.add(campoDoChat);
        fake.innerTexts.put(itensDePessoas(), List.of("Ana Souza (Meeting host)\nOrganizer", "Ouvira Notetaker (You)", "Bruno (Presenting)", "Ana Souza"));

        assertEquals(List.of("Ana Souza", "Bruno"), bot.participantNames(fake.page, "Ouvira Notetaker"));
        assertFalse(fake.clicked.contains(pessoas), "o painel já estava aberto");
    }

    @Test
    void abreOPainelDePessoasEDepoisVoltaParaOChat() {
        fake.visible.add(pessoas);
        fake.visible.add(botaoDoChat);
        fake.appearsAfterWaits.put(itensDePessoas(), 1);
        fake.innerTexts.put(itensDePessoas(), List.of("Carla"));

        assertEquals(List.of("Carla"), bot.participantNames(fake.page, "Ouvira Notetaker"));
        assertEquals(List.of(pessoas, botaoDoChat), fake.clicked, "o /sair-ouvira chega pelo chat, que precisa ficar aberto");
    }

    @Test
    void painelQueNaoDaParaLerDevolveListaVaziaEReabreOChat() {
        fake.visible.add(itensDePessoas());
        fake.visible.add(botaoDoChat);
        fake.brokenInnerTexts.add(itensDePessoas());

        assertEquals(List.of(), bot.participantNames(fake.page, "Ouvira Notetaker"));
        assertEquals(List.of(botaoDoChat), fake.clicked);
    }

    @Test
    void comOBotaoDeSairNaTelaEstaNaChamada() {
        fake.visible.add(sair);
        assertEquals(PageState.IN_CALL, bot.state(fake.page));
    }

    @Test
    void oBotaoDeSairValeMaisQueUmTextoDaSalaDeEsperaQueFicouNaTela() {
        fake.visible.add(sair);
        fake.texts.add(textoDaSalaDeEspera());
        assertEquals(PageState.IN_CALL, bot.state(fake.page));
    }

    @Test
    void paginaVaziaOuRecarregandoFicaDesconhecida() {
        assertEquals(PageState.UNKNOWN, bot.state(fake.page));
        fake.texts.add("The meeting has ended");
        fake.brokenText = true;
        fake.broken.add(sair);
        assertEquals(PageState.UNKNOWN, bot.state(fake.page));
    }

    @Test
    void abaQueTravouOuFechouSumiuEmVezDeFicarDesconhecida() {
        fake.broken.add(sair);   // com a aba travada, toda leitura da tela falha
        fake.brokenText = true;
        fake.probeError = new com.microsoft.playwright.PlaywrightException("Target crashed");
        assertEquals(PageState.GONE, bot.state(fake.page));

        fake.probeError = null;
        fake.closed = true;
        assertEquals(PageState.GONE, bot.state(fake.page));
    }

    @Test
    void semMotivoNaTelaAFalhaDeEntradaFicaDesconhecida() {
        assertEquals(MeetingBot.JoinProblem.UNKNOWN, bot.joinProblem(fake.page));
        fake.texts.add("This meeting link is invalid");
        fake.brokenText = true;   // página recarregando: não lança, só não sabe
        assertEquals(MeetingBot.JoinProblem.UNKNOWN, bot.joinProblem(fake.page));
    }

    @Test
    void othersCountDescontaOProprioRobo() {
        fake.evaluateResults.put(pessoas, 4);
        assertEquals(3, bot.othersCount(fake.page));
        fake.evaluateResults.put(pessoas, 5.0);   // número do JavaScript pode vir como Double
        assertEquals(4, bot.othersCount(fake.page));
    }

    @Test
    void othersCountComSoORoboOuContagemZeradaDevolveZero() {
        fake.evaluateResults.put(pessoas, 1);
        assertEquals(0, bot.othersCount(fake.page));
        fake.evaluateResults.put(pessoas, 0);
        assertEquals(0, bot.othersCount(fake.page));
    }

    @Test
    void othersCountDevolveMenosUmQuandoNaoDaParaContar() {
        assertEquals(-1, bot.othersCount(fake.page), "botão de pessoas não está na tela");
        fake.evaluateError = new RuntimeException("página recarregando");
        assertEquals(-1, bot.othersCount(fake.page));
    }

    @Test
    void newChatMessagesDevolveSoAsMensagensNovas() {
        fake.visible.add(campoDoChat);
        List<String> chat = new ArrayList<>(List.of("oi", "bom dia"));
        fake.innerTexts.put(mensagens, chat);
        assertEquals(List.of("oi", "bom dia"), bot.newChatMessages(fake.page));

        chat.add("/sair-ouvira");
        fake.innerTexts.put(mensagens, chat);
        assertEquals(List.of("/sair-ouvira"), bot.newChatMessages(fake.page));
    }

    @Test
    void newChatMessagesSemMensagemNovaDevolveListaVazia() {
        fake.visible.add(campoDoChat);
        fake.innerTexts.put(mensagens, List.of("oi"));
        assertEquals(List.of("oi"), bot.newChatMessages(fake.page));
        assertEquals(List.of(), bot.newChatMessages(fake.page));
        fake.innerTexts.put(mensagens, List.of());
        assertEquals(List.of(), bot.newChatMessages(fake.page), "o chat redesenhado com menos itens não repete nada");
    }

    @Test
    void newChatMessagesAbreOChatQuandoEstaFechado() {
        fake.visible.add(botaoDoChat);
        fake.innerTexts.put(mensagens, List.of("oi"));
        assertEquals(List.of("oi"), bot.newChatMessages(fake.page));
        assertEquals(List.of(botaoDoChat), fake.clicked);
    }

    @Test
    void newChatMessagesNaoLancaQuandoOChatSome() {
        fake.visible.add(campoDoChat);
        fake.brokenInnerTexts.add(mensagens);
        assertEquals(List.of(), bot.newChatMessages(fake.page));
    }
}

package app.ouvira.api.provider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

class WhisperHallucinationsTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "Legenda por Sônia Ruberti",
            " Legenda por Sônia Ruberti.",
            "Legendas pela comunidade Amara.org",
            "Legendas: Fulano de Tal",
            "Tradução e legendas por Equipe X",
            "Transcrição e legendas: Ana",
            "Obrigado por assistir!",
            "Obrigada por assistir.",
            "Inscreva-se no canal!",
            "Thanks for watching!",
            "Subtitles by the Amara.org community",
            "Transcrição de uma reunião em português do Brasil, com acentuação e pontuação corretas.",
            "   ",
            "...",
    })
    void tiraInvencoesConhecidas(String text) {
        assertTrue(WhisperHallucinations.isHallucination(text, null, null), text);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Vamos revisar a legenda do vídeo de lançamento amanhã.",
            "Obrigado por assistir à apresentação, agora vamos às perguntas.",
            "A tradução do contrato ficou com a Ana.",
            "Bom dia, pessoal.",
            "Legenda",
            "Revisão do contrato ficou pra amanhã",
            "Revisão de código é na quinta",
            "Tradução do documento sai sexta",
            "Legenda da imagem está errada",
            "Transcrição da reunião de ontem ficou boa",
            "Revisão por pares é na sexta depois do almoço com o time todo",
    })
    void mantemFalaDeVerdade(String text) {
        assertFalse(WhisperHallucinations.isHallucination(text, null, null), text);
    }

    @Test
    void silencioComBaixaConfiancaSai() {
        assertTrue(WhisperHallucinations.isHallucination("Tchau.", 0.92, -1.3));
    }

    @Test
    void silencioProvavelComTextoConfiavelFica() {
        assertFalse(WhisperHallucinations.isHallucination("Tchau.", 0.92, -0.2), "o texto é confiável: o Whisper ouviu algo");
        assertFalse(WhisperHallucinations.isHallucination("Tchau.", 0.3, -1.3), "provavelmente há fala");
    }

    @Test
    void normalizaAcentoPontuacaoECaixa() {
        assertEquals("legenda por sonia ruberti", WhisperHallucinations.normalize(" Legenda por Sônia Ruberti! "));
    }

    @Test
    void creditoDeTraducaoLongoSoSaiNoSilencio() {
        String longo = "Tradução por Fulano de Tal e equipe de revisão do estúdio";
        assertFalse(WhisperHallucinations.isHallucination(longo, 0.1, -0.3));
        assertTrue(WhisperHallucinations.isHallucination(longo, 0.5, -0.3));
        assertTrue(WhisperHallucinations.isHallucination("Revisão: Ana", null, null));
    }
}

package com.applklava.keyboard;

import org.junit.Before;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WordDictionaryTest {

    private WordDictionary dict;

    @Before
    public void setUp() {
        dict = new WordDictionary();
    }

    @Test
    public void lexiconsAreSubstantiallyLarger() {
        assertTrue("RU lexicon too small: " + dict.wordCount(false), dict.wordCount(false) >= 30000);
        assertTrue("EN lexicon too small: " + dict.wordCount(true), dict.wordCount(true) >= 20000);
        assertTrue(dict.contains("спасибо", false));
        assertTrue(dict.contains("пожалуйста", false));
        assertTrue(dict.contains("привет", false));
        assertTrue(dict.contains("алматы", false));
        assertTrue(dict.contains("hello", true));
        assertTrue(dict.contains("thanks", true));
        assertTrue(dict.contains("because", true));
    }

    @Test
    public void prefixCompletionSuggestsEverydayWords() {
        List<String> ru = dict.suggestions("спаси", "напиши спаси", false, 3);
        assertTrue(ru.toString(), ru.contains("спасибо"));

        List<String> priv = dict.suggestions("приве", "", false, 3);
        assertTrue(priv.toString(), priv.contains("привет"));

        List<String> en = dict.suggestions("hel", "", true, 3);
        assertTrue(en.toString(), en.contains("hello") || en.contains("help"));

        List<String> th = dict.suggestions("than", "say than", true, 3);
        assertTrue(th.toString(), th.contains("thanks") || th.contains("thank"));
    }

    @Test
    public void prefixRankingPrefersFrequentWords() {
        List<String> ru = dict.suggestions("хор", "", false, 3);
        assertFalse(ru.isEmpty());
        assertTrue(ru.toString(), ru.get(0).startsWith("хор") || ru.contains("хорошо"));
        assertTrue(ru.toString(), ru.contains("хорошо") || ru.contains("хорошо"));

        List<String> en = dict.suggestions("tha", "", true, 3);
        assertFalse(en.isEmpty());
        // "that" / "thanks" / "thank" are all frequent; a rare tha* should not lead.
        assertTrue(en.toString(), en.get(0).startsWith("tha"));
        int thanks = indexOfPrefix(en, "thank");
        int rare = indexOfExact(en, "thatcher");
        if (thanks >= 0 && rare >= 0) {
            assertTrue(thanks < rare);
        }
    }

    @Test
    public void nextWordUsesPreviousWordAfterSpace() {
        List<String> ru = dict.suggestions("", "как ", false, 3);
        assertTrue(ru.toString(), ru.contains("дела") || ru.contains("ты"));

        List<String> en = dict.suggestions("", "how ", true, 3);
        assertTrue(en.toString(), en.contains("are"));

        List<String> thanks = dict.suggestions("", "thank ", true, 3);
        assertTrue(thanks.toString(), thanks.contains("you"));
    }

    @Test
    public void trigramBoostsSentenceFit() {
        List<String> en = dict.suggestions("", "how are ", true, 3);
        assertTrue(en.toString(), en.contains("you"));

        List<WordDictionary.Suggestion> detailed = dict.suggestDetailed("", "how are ", true, 3);
        assertEquals(WordDictionary.KIND_NEXT, detailed.get(0).kind);
        assertEquals("you", detailed.get(0).word);
    }

    @Test
    public void typoCorrectionDoesNotFightExactWord() {
        List<WordDictionary.Suggestion> exact = dict.suggestDetailed("привет", "ну привет", false, 3);
        assertFalse(exact.isEmpty());
        assertEquals("привет", exact.get(0).word);
        assertEquals(WordDictionary.KIND_TYPED, exact.get(0).kind);
        for (int i = 1; i < exact.size(); i++) {
            assertTrue(exact.get(i).word, exact.get(i).kind != WordDictionary.KIND_CORRECT);
        }

        List<WordDictionary.Suggestion> typo = dict.suggestDetailed("привт", "ну привт", false, 3);
        boolean found = false;
        for (WordDictionary.Suggestion s : typo) {
            if ("привет".equals(s.word)) {
                found = true;
                assertEquals(WordDictionary.KIND_CORRECT, s.kind);
            }
        }
        assertTrue(typo.toString(), found);

        List<String> enTypo = dict.suggestions("hellp", "", true, 3);
        assertTrue(enTypo.toString(), enTypo.contains("hello") || enTypo.contains("help"));
    }

    @Test
    public void sentenceContextPrefersFittingCandidate() {
        List<String> afterKak = dict.suggestions("де", "как де", false, 3);
        assertTrue(afterKak.toString(), afterKak.contains("дела") || afterKak.get(0).startsWith("де"));
        if (afterKak.contains("дела") && afterKak.contains("день")) {
            assertTrue(afterKak.indexOf("дела") <= afterKak.indexOf("день"));
        }
    }

    @Test
    public void customWordIsSuggestedAndNotATypo() {
        dict.setUserWords(java.util.Arrays.asList("апплклава", "nanoboard"));

        assertTrue(dict.contains("апплклава", false));
        assertTrue(dict.contains("nanoboard", true));
        assertTrue(dict.isUserWord("апплклава", false));

        List<String> ru = dict.suggestions("аппл", "", false, 3);
        assertTrue(ru.toString(), ru.contains("апплклава"));

        List<WordDictionary.Suggestion> exact = dict.suggestDetailed("апплклава", "это апплклава", false, 3);
        assertFalse(exact.isEmpty());
        assertEquals("апплклава", exact.get(0).word);
        assertEquals(WordDictionary.KIND_TYPED, exact.get(0).kind);
        for (int i = 1; i < exact.size(); i++) {
            assertTrue(exact.get(i).word, exact.get(i).kind != WordDictionary.KIND_CORRECT);
        }

        List<String> en = dict.suggestions("nano", "", true, 3);
        assertTrue(en.toString(), en.contains("nanoboard"));

        dict.setUserWords(java.util.Collections.emptyList());
        assertFalse(dict.contains("апплклава", false));
        List<String> gone = dict.suggestions("аппл", "", false, 3);
        assertFalse(gone.toString(), gone.contains("апплклава"));
    }

    @Test
    public void realWordFormsAreNotRewritten() {
        assertTrue(dict.formsReady(false));
        assertTrue(dict.formsReady(true));
        assertTrue("RU forms too small: " + dict.formCount(false), dict.formCount(false) >= 1_200_000);
        String[] forms = {
                "меня", "меняет", "словарем", "словарём", "словарь", "словарями",
                "мне", "мной", "словарю", "делаю", "делаешь", "писал", "писала",
                "делам", "делах", "книгой", "напишу", "хорошему", "привета", "привету",
                "вообще-то", "наконец-то", "какая-то", "кого-то", "нью-йорке"
        };
        for (String form : forms) {
            assertTrue(form, dict.contains(form, false));
            List<WordDictionary.Suggestion> got = dict.suggestDetailed(form, form, false, 3);
            assertFalse(form + " " + got, got.isEmpty());
            assertEquals(form, got.get(0).word);
            assertEquals(form, WordDictionary.KIND_TYPED, got.get(0).kind);
            for (int i = 1; i < got.size(); i++) {
                assertTrue(form + " rewritten as " + got.get(i).word,
                        got.get(i).kind != WordDictionary.KIND_CORRECT);
            }
            assertFalse(form + " would be replaced on space", spaceWouldReplace(form, false));
        }
    }

    /** Same rule as the keyboard space bar: replace only an unknown token. */
    private boolean spaceWouldReplace(String typed, boolean english) {
        if (typed.length() < 3) return false;
        if (!dict.formsReady(english)) return false;
        if (dict.contains(typed, english) || dict.isUserWord(typed, english)) return false;
        List<WordDictionary.Suggestion> sug = dict.suggestDetailed(typed, typed, english, 3);
        for (WordDictionary.Suggestion s : sug) {
            if (s.kind == WordDictionary.KIND_CORRECT && s.word != null
                    && !s.word.equalsIgnoreCase(typed)) {
                return true;
            }
        }
        return false;
    }

    @Test
    public void neighborAndSwapTyposPreferTheIntendedWord() {
        List<String> neighbor = dict.suggestions("привеь", "привеь", false, 3);
        assertEquals(neighbor.toString(), "привет", neighbor.get(0));

        List<String> dela = dict.suggestions("делп", "как делп", false, 3);
        assertEquals(dela.toString(), "дела", dela.get(0));

        List<String> swap = dict.suggestions("thier", "thier", true, 3);
        assertEquals(swap.toString(), "their", swap.get(0));

        List<String> receive = dict.suggestions("recieve", "", true, 3);
        assertTrue(receive.toString(), receive.contains("receive"));

        assertTrue(spaceWouldReplace("привеь", false));
        assertTrue(spaceWouldReplace("thier", true));
    }

    @Test
    public void typedCapitalizationIsKeptOnTheSuggestionChip() {
        List<WordDictionary.Suggestion> ru = dict.suggestDetailed("Мороз", "Мороз", false, 3);
        assertFalse(ru.isEmpty());
        assertEquals("Мороз", ru.get(0).word);
        assertEquals(WordDictionary.KIND_TYPED, ru.get(0).kind);
        assertFalse(spaceWouldReplace("Мороз", false));

        List<WordDictionary.Suggestion> en = dict.suggestDetailed("Their", "Their", true, 3);
        assertFalse(en.isEmpty());
        assertEquals("Their", en.get(0).word);
        assertEquals(WordDictionary.KIND_TYPED, en.get(0).kind);
    }

    @Test
    public void attestedPushkinFormsStayUnchanged() {
        String[] forms = {
                "пробужденье", "Преданья", "Отверзлись", "мудрыя", "водвинул", "виждь",
                "тленья", "Веленью", "приемли", "содроганье", "прозябанье", "заростет",
                "Тунгуз", "оспоривай", "томленьях"
        };
        for (String form : forms) {
            assertTrue(form, dict.contains(form, false));
            List<WordDictionary.Suggestion> got = dict.suggestDetailed(form, form, false, 3);
            assertFalse(form + " " + got, got.isEmpty());
            assertEquals(form, got.get(0).word);
            assertEquals(form, WordDictionary.KIND_TYPED, got.get(0).kind);
            assertFalse(form + " would be replaced on space", spaceWouldReplace(form, false));
        }
    }

    @Test
    public void letterBoostStaysNormalized() {
        float ruO = dict.letterBoost('о', false);
        float enE = dict.letterBoost('e', true);
        assertTrue(ruO > 0f && ruO <= 1.01f);
        assertTrue(enE > 0f && enE <= 1.01f);
        float next = dict.nextLetterBoost("приве", 'т', false);
        assertTrue(next > 0f && next <= 1.01f);
        java.util.Map<Character, Float> row = dict.nextLetterBoostMap("приве", false);
        Float mapped = row.get('т');
        assertTrue(mapped != null && Math.abs(mapped - next) < 0.02f);
    }

    private static int indexOfPrefix(List<String> words, String prefix) {
        for (int i = 0; i < words.size(); i++) {
            if (words.get(i).startsWith(prefix)) return i;
        }
        return -1;
    }

    private static int indexOfExact(List<String> words, String w) {
        return words.indexOf(w);
    }
}

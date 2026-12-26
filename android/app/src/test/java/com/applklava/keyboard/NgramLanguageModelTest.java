package com.applklava.keyboard;

import org.junit.Before;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NgramLanguageModelTest {

    private WordDictionary dict;

    @Before
    public void setUp() {
        dict = new WordDictionary();
    }

    @Test
    public void modelLoadsForBothLanguages() {
        assertTrue("Russian n-gram model should load", dict.languageModelReady(false));
        assertTrue("English n-gram model should load", dict.languageModelReady(true));
    }

    @Test
    public void publicDomainContextYieldsPlausibleNextWord() {
        List<String> enHow = dict.suggestions("", "how ", true, 5);
        System.out.println("EN next after «how »: " + enHow);
        assertFalse(enHow.toString(), enHow.isEmpty());
        assertTrue(enHow.toString(), enHow.contains("are") || enHow.contains("do") || enHow.contains("can"));

        List<String> enHowAre = dict.suggestions("", "how are ", true, 5);
        System.out.println("EN next after «how are »: " + enHowAre);
        assertTrue(enHowAre.toString(), enHowAre.contains("you"));

        List<String> ruKak = dict.suggestions("", "как ", false, 5);
        System.out.println("RU next after «как »: " + ruKak);
        assertFalse(ruKak.toString(), ruKak.isEmpty());
        assertTrue(ruKak.toString(),
                ruKak.contains("дела") || ruKak.contains("ты") || ruKak.contains("же")
                        || ruKak.contains("будто") || ruKak.contains("он"));

        List<String> ruYaNe = dict.suggestions("", "я не ", false, 5);
        System.out.println("RU next after «я не »: " + ruYaNe);
        assertFalse(ruYaNe.toString(), ruYaNe.isEmpty());
        boolean ruPlausible = false;
        for (String w : ruYaNe) {
            if (w != null && dict.contains(w, false)) {
                ruPlausible = true;
                break;
            }
        }
        assertTrue(ruYaNe.toString(), ruPlausible);
    }

    @Test
    public void knownFormsStayUnchangedWhenModelIsLoaded() {
        assertTrue(dict.languageModelReady(false));
        String[] forms = {"словарем", "меня", "Мороз", "пробужденье"};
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

        List<String> typo = dict.suggestions("привеь", "привеь", false, 3);
        assertEquals(typo.toString(), "привет", typo.get(0));
        List<String> swap = dict.suggestions("thier", "thier", true, 3);
        assertEquals(swap.toString(), "their", swap.get(0));
    }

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
}

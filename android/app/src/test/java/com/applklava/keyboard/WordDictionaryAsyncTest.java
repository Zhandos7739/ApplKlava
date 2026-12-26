package com.applklava.keyboard;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WordDictionaryAsyncTest {

    @Test
    public void backgroundLoadDoesNotRewriteUntilFormsAreReady() throws Exception {
        WordDictionary dict = new WordDictionary(null, true, null);
        if (!dict.formsReady(false)) {
            assertTrue(dict.contains("привеь", false));
            List<WordDictionary.Suggestion> before = dict.suggestDetailed("привеь", "привеь", false, 3);
            for (WordDictionary.Suggestion s : before) {
                assertTrue(before.toString(), s.kind != WordDictionary.KIND_CORRECT);
            }
        }

        long deadline = System.currentTimeMillis() + 15_000;
        while ((!dict.formsReady(false) || !dict.formsReady(true)) && System.currentTimeMillis() < deadline) {
            Thread.sleep(10);
        }
        assertTrue("Russian forms must load", dict.formsReady(false));
        assertTrue("English forms must load", dict.formsReady(true));
        assertTrue(dict.contains("меня", false));
        assertTrue(dict.contains("меняет", false));
        assertTrue(dict.contains("словарем", false));
        assertTrue(dict.contains("словарь", false));

        List<String> ru = dict.suggestions("привеь", "привеь", false, 3);
        assertEquals(ru.toString(), "привет", ru.get(0));
        List<String> en = dict.suggestions("thier", "thier", true, 3);
        assertEquals(en.toString(), "their", en.get(0));
    }
}

package com.applklava.keyboard;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class UserLexiconTest {

    @Test
    public void addListAndDeleteRoundTrip() {
        UserLexicon lex = new UserLexicon();
        assertTrue(lex.add("Апплклава"));
        assertTrue(lex.add("NanoBoard"));
        assertFalse(lex.add("апплклава"));
        assertFalse(lex.add(""));
        assertFalse(lex.add("два слова"));
        assertEquals(2, lex.size());
        assertTrue(lex.contains("апплклава"));
        assertTrue(lex.forLanguage(false).contains("апплклава"));
        assertTrue(lex.forLanguage(true).contains("nanoboard"));

        String stored = lex.save();
        UserLexicon again = new UserLexicon();
        again.load(stored);
        assertEquals(2, again.size());
        assertTrue(again.remove("nanoboard"));
        assertFalse(again.contains("nanoboard"));
        assertTrue(again.contains("апплклава"));
    }

    @Test
    public void parseSkipsJunk() {
        List<String> parsed = UserLexicon.parse("окслово\n\n123\nHello\nhello");
        assertEquals(2, parsed.size());
        assertEquals("окслово", parsed.get(0));
        assertEquals("hello", parsed.get(1));
    }
}

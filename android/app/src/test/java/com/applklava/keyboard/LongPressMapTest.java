package com.applklava.keyboard;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class LongPressMapTest {

    @Test
    public void yeMapsToYo() {
        assertEquals("ё", LongPressMap.primary("е", false));
        assertEquals("Ё", LongPressMap.primary("е", true));
        assertEquals("Ё", LongPressMap.primary("Е", false));
        assertTrue(LongPressMap.hasAlternates("е", false));
    }

    @Test
    public void punctuationHasAlternates() {
        String[] comma = LongPressMap.alternates(",", false);
        assertTrue(comma.length >= 2);
        assertEquals("!", comma[0]);
        String[] period = LongPressMap.alternates(".", false);
        assertEquals("…", period[0]);
    }

    @Test
    public void plainLetterHasNoHoldOutput() {
        assertFalse(LongPressMap.hasAlternates("а", false));
        assertNull(LongPressMap.primary("к", false));
        assertFalse(LongPressMap.hasAlternates("␣", false));
        assertFalse(LongPressMap.hasAlternates("⌫", false));
    }

    @Test
    public void hyphenHoldInsertsEmDash() {
        assertEquals("—", LongPressMap.primary("-", false));
        String[] alts = LongPressMap.alternates("-", false);
        assertEquals("—", alts[0]);
        assertTrue(alts.length >= 2);
        String[] period = LongPressMap.alternates(".", false);
        assertEquals("…", period[0]);
        boolean hasDash = false;
        for (String p : period) if ("—".equals(p)) hasDash = true;
        assertTrue(hasDash);
    }

    @Test
    public void englishEOffersAccents() {
        String[] alts = LongPressMap.alternates("e", false);
        assertEquals("é", alts[0]);
        assertEquals("É", LongPressMap.primary("e", true));
    }
}

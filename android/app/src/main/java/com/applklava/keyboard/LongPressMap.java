package com.applklava.keyboard;

import java.util.Locale;

/**
 * Long-press alternates for a normal phone keyboard.
 * Short tap still types the base key; hold commits the chosen alternate.
 */
public final class LongPressMap {

    private LongPressMap() {}

    public static String[] alternates(String label, boolean shifted) {
        if (label == null || label.isEmpty()) return EMPTY;
        if (label.length() == 1) {
            char c = label.charAt(0);
            if (shifted && Character.isLetter(c)) {
                c = Character.toUpperCase(c);
            }
            String[] hit = forChar(c);
            if (hit != EMPTY) return hit;
        }
        return forChar(label.charAt(0));
    }

    public static boolean hasAlternates(String label, boolean shifted) {
        return alternates(label, shifted).length > 0;
    }

    /** Primary alternate shown first (ё for е). */
    public static String primary(String label, boolean shifted) {
        String[] alts = alternates(label, shifted);
        return alts.length == 0 ? null : alts[0];
    }

    private static final String[] EMPTY = new String[0];

    private static String[] forChar(char c) {
        switch (c) {
            case 'е': return new String[]{"ё"};
            case 'Е': return new String[]{"Ё"};
            case 'ь': return new String[]{"ъ"};
            case 'Ь': return new String[]{"Ъ"};
            case 'e': return new String[]{"é", "è", "ê", "ë"};
            case 'E': return new String[]{"É", "È", "Ê", "Ë"};
            case ',': return new String[]{"!", "?", ";", ":"};
            case '.': return new String[]{"…", "?", "!", "—"};
            case '?': return new String[]{"¿"};
            case '!': return new String[]{"¡"};
            case '-': return new String[]{"—", "–"};
            case '—': return new String[]{"–", "-"};
            case '–': return new String[]{"—", "-"};
            case '\'': return new String[]{"’", "\""};
            case '"': return new String[]{"“", "”", "«", "»"};
            default:
                return EMPTY;
        }
    }

    public static String displayBase(String label, boolean shifted) {
        if (label == null) return "";
        if (shifted && label.length() == 1 && Character.isLetter(label.charAt(0))) {
            return label.toUpperCase(Locale.ROOT);
        }
        return label;
    }
}

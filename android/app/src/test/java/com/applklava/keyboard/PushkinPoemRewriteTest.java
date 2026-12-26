package com.applklava.keyboard;

import org.junit.BeforeClass;
import org.junit.Test;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertTrue;

/**
 * Walks saved Pushkin texts the way the IME sees a finished word and fails
 * if space autocorrect or a correction suggestion would replace that token.
 */
public class PushkinPoemRewriteTest {

    private static final String[][] POEMS = {
            {"Я вас любил: любовь ещё, быть может…", "/pushkin/ya_vas_lyubil.txt"},
            {"Я помню чудное мгновенье…", "/pushkin/ya_pomnyu_chudnoe.txt"},
            {"Зимнее утро", "/pushkin/zimnee_utro.txt"},
            {"У лукоморья дуб зелёный…", "/pushkin/u_lukomorya.txt"},
            {"Пророк", "/pushkin/prorok.txt"},
            {"Я памятник себе воздвиг нерукотворный", "/pushkin/pamyatnik.txt"},
            {"Узник", "/pushkin/uznik.txt"},
    };

    private static WordDictionary dict;

    @BeforeClass
    public static void loadDictionary() {
        dict = new WordDictionary();
        assertTrue("Russian forms must load", dict.formsReady(false));
    }

    @Test
    public void poemTokensAreNotRewritten() throws Exception {
        List<String> changes = new ArrayList<>();
        int total = 0;
        StringBuilder report = new StringBuilder();
        for (String[] poem : POEMS) {
            String text = readResource(poem[1]);
            List<Token> tokens = tokenize(text);
            total += tokens.size();
            int poemChanges = 0;
            report.append(poem[0]).append(": ").append(tokens.size()).append(" words\n");
            for (Token token : tokens) {
                Rewrite rewrite = inspect(token);
                if (rewrite != null) {
                    poemChanges++;
                    String line = poem[0] + " | typed «" + token.word + "» → «" + rewrite.replacement
                            + "» | " + rewrite.why;
                    changes.add(line);
                    report.append("  CHANGE ").append(line).append('\n');
                }
            }
            if (poemChanges == 0) {
                report.append("  no changes\n");
            }
        }
        report.append("total words checked: ").append(total).append('\n');
        report.append("changes: ").append(changes.size()).append('\n');
        System.out.println(report);
        assertTrue("no poem words were tokenized", total > 200);
        assertTrue(report.toString(), changes.isEmpty());
    }

    /** Same rule as KlavaKeyboardView.applySpaceCorrection, plus a KIND_CORRECT chip. */
    private static Rewrite inspect(Token token) {
        String typed = token.word;
        String sentence = token.sentenceBefore;
        List<WordDictionary.Suggestion> sug = dict.suggestDetailed(typed, sentence, false, 3);

        String spaceReplacement = spaceReplacement(typed, sug);
        String correction = firstCorrection(typed, sug);
        String typedChip = typedSuggestion(typed, sug);

        if (spaceReplacement == null && correction == null && typedChip == null) {
            return null;
        }
        String replacement = spaceReplacement != null ? spaceReplacement
                : (correction != null ? correction : typedChip);
        return new Rewrite(replacement, why(typed, replacement, spaceReplacement != null));
    }

    /** The typed-word chip must keep the finished token exactly, including case. */
    private static String typedSuggestion(String typed, List<WordDictionary.Suggestion> sug) {
        if (!dict.contains(typed, false)) return null;
        if (sug.isEmpty()) return typed;
        WordDictionary.Suggestion first = sug.get(0);
        if (first.kind == WordDictionary.KIND_TYPED && typed.equals(first.word)) return null;
        if (first.word != null && !typed.equals(first.word)
                && first.kind != WordDictionary.KIND_NEXT
                && first.kind != WordDictionary.KIND_COMPLETE) {
            return first.word;
        }
        for (WordDictionary.Suggestion s : sug) {
            if (s.kind == WordDictionary.KIND_TYPED && s.word != null && !typed.equals(s.word)) {
                return s.word;
            }
        }
        return null;
    }

    private static String spaceReplacement(String prefix, List<WordDictionary.Suggestion> sug) {
        if (prefix.length() < 3) return null;
        if (!dict.formsReady(false)) return null;
        if (dict.contains(prefix, false) || dict.isUserWord(prefix, false)) return null;
        for (WordDictionary.Suggestion s : sug) {
            if (s.kind != WordDictionary.KIND_CORRECT || s.word == null) continue;
            if (s.word.equalsIgnoreCase(prefix)) continue;
            return s.word;
        }
        return null;
    }

    private static String firstCorrection(String typed, List<WordDictionary.Suggestion> sug) {
        for (WordDictionary.Suggestion s : sug) {
            if (s.kind == WordDictionary.KIND_CORRECT && s.word != null
                    && !s.word.equalsIgnoreCase(typed)) {
                return s.word;
            }
        }
        return null;
    }

    private static String why(String typed, String replacement, boolean space) {
        String lower = typed.toLowerCase(Locale.ROOT);
        boolean known = dict.contains(typed, false);
        StringBuilder why = new StringBuilder();
        why.append(space ? "space would replace" : "correction suggestion");
        if (!known) why.append("; missing form");
        if (typed.indexOf('-') >= 0) why.append("; hyphen");
        if (!typed.equals(lower)) why.append("; capitalization");
        String foldedTyped = WordDictionary.fold(lower);
        String foldedRepl = WordDictionary.fold(replacement.toLowerCase(Locale.ROOT));
        if (!foldedTyped.equals(lower) || typed.indexOf('ё') >= 0 || typed.indexOf('Ё') >= 0
                || replacement.indexOf('ё') >= 0) {
            if (!foldedTyped.equals(foldedRepl) && (lower.indexOf('е') >= 0 || lower.indexOf('ё') >= 0)) {
                why.append("; ё/е");
            } else if (!lower.equals(replacement.toLowerCase(Locale.ROOT))
                    && foldedTyped.equals(foldedRepl)) {
                why.append("; ё/е only");
            }
        }
        if (!known && replacement != null) {
            why.append("; candidate from lexicon/forms neighborhood");
        }
        return why.toString();
    }

    static List<Token> tokenize(String text) {
        List<Token> out = new ArrayList<>();
        int i = 0;
        int n = text.length();
        while (i < n) {
            if (!isWordChar(text.charAt(i))) {
                i++;
                continue;
            }
            int start = i;
            while (i < n && isWordChar(text.charAt(i))) i++;
            String word = text.substring(start, i);
            String before = text.substring(0, i);
            out.add(new Token(word, sentenceBefore(before)));
        }
        return out;
    }

    /** Same word characters as KlavaImeService.currentWordPrefix. */
    static boolean isWordChar(char c) {
        return Character.isLetter(c) || c == '\'' || c == '-' || c == 'ё' || c == 'Ё';
    }

    /** Same sentence cut as KlavaImeService.sentenceBeforeCursor, including the current token. */
    static String sentenceBefore(String beforeCursor) {
        if (beforeCursor == null || beforeCursor.isEmpty()) return "";
        String s = beforeCursor;
        if (s.length() > 240) s = s.substring(s.length() - 240);
        int cut = -1;
        for (int i = s.length() - 1; i >= 0; i--) {
            char c = s.charAt(i);
            if (c == '.' || c == '!' || c == '?' || c == '\n') {
                cut = i;
                break;
            }
        }
        if (cut >= 0 && cut + 1 < s.length()) {
            return s.substring(cut + 1).trim();
        }
        return s;
    }

    private static String readResource(String path) throws Exception {
        InputStream in = PushkinPoemRewriteTest.class.getResourceAsStream(path);
        if (in == null) throw new AssertionError("missing " + path);
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(line);
        }
        reader.close();
        return sb.toString();
    }

    static final class Token {
        final String word;
        final String sentenceBefore;
        Token(String word, String sentenceBefore) {
            this.word = word;
            this.sentenceBefore = sentenceBefore;
        }
    }

    static final class Rewrite {
        final String replacement;
        final String why;
        Rewrite(String replacement, String why) {
            this.replacement = replacement;
            this.why = why;
        }
    }
}

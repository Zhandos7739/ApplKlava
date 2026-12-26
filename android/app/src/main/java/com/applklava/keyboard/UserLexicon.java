package com.applklava.keyboard;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Manually added dictionary words. Stored as newline-separated text.
 * No Android dependency so unit tests can cover add / suggest / delete.
 */
public final class UserLexicon {

    public static final int MAX_WORDS = 400;
    public static final int MAX_LEN = 32;

    private final LinkedHashSet<String> words = new LinkedHashSet<>();

    public static String normalize(String raw) {
        if (raw == null) return "";
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty() || s.length() > MAX_LEN) return "";
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetter(c) || c == '-' || c == '\'' || c == 'ё') {
                out.append(c);
            } else {
                return "";
            }
        }
        return out.toString();
    }

    public static boolean isEnglish(String word) {
        if (word == null || word.isEmpty()) return false;
        boolean latin = false;
        for (int i = 0; i < word.length(); i++) {
            char c = Character.toLowerCase(word.charAt(i));
            if (c >= 'a' && c <= 'z') latin = true;
            else if (Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CYRILLIC) return false;
        }
        return latin;
    }

    public static List<String> parse(String stored) {
        List<String> out = new ArrayList<>();
        if (stored == null || stored.isEmpty()) return out;
        String[] lines = stored.split("\n");
        Set<String> seen = new LinkedHashSet<>();
        for (String line : lines) {
            String n = normalize(line);
            if (n.isEmpty() || !seen.add(n)) continue;
            out.add(n);
            if (out.size() >= MAX_WORDS) break;
        }
        return out;
    }

    public static String serialize(Iterable<String> words) {
        StringBuilder sb = new StringBuilder();
        if (words == null) return "";
        for (String w : words) {
            String n = normalize(w);
            if (n.isEmpty()) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(n);
        }
        return sb.toString();
    }

    public void load(String stored) {
        words.clear();
        words.addAll(parse(stored));
    }

    public String save() {
        return serialize(words);
    }

    public boolean add(String raw) {
        String n = normalize(raw);
        if (n.isEmpty() || words.contains(n) || words.size() >= MAX_WORDS) return false;
        words.add(n);
        return true;
    }

    public boolean remove(String raw) {
        String n = normalize(raw);
        if (n.isEmpty()) return false;
        return words.remove(n);
    }

    public boolean contains(String raw) {
        String n = normalize(raw);
        return !n.isEmpty() && words.contains(n);
    }

    public List<String> all() {
        return new ArrayList<>(words);
    }

    public List<String> forLanguage(boolean english) {
        List<String> out = new ArrayList<>();
        for (String w : words) {
            if (isEnglish(w) == english) out.add(w);
        }
        return out;
    }

    public int size() {
        return words.size();
    }
}

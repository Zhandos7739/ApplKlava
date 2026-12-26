package com.applklava.keyboard;

import android.content.Context;
import android.content.res.AssetManager;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Compact unigram / bigram / trigram counts trained from public-domain text.
 * Used only to rank next-word suggestions. It never rewrites a typed token.
 */
final class NgramLanguageModel {
    final boolean ready;
    final String lang;
    private final Map<String, Integer> unigrams;
    private final Map<String, List<String>> bigrams;
    private final Map<String, List<String>> trigrams;

    private NgramLanguageModel(boolean ready, String lang,
                               Map<String, Integer> unigrams,
                               Map<String, List<String>> bigrams,
                               Map<String, List<String>> trigrams) {
        this.ready = ready;
        this.lang = lang;
        this.unigrams = unigrams;
        this.bigrams = bigrams;
        this.trigrams = trigrams;
    }

    static NgramLanguageModel missing(String lang) {
        return new NgramLanguageModel(false, lang,
                Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap());
    }

    static NgramLanguageModel load(Context context, String asset, String lang) {
        InputStream in = null;
        try {
            in = open(context, asset);
            if (in == null) {
                WordDictionary.logError("Missing language-model asset " + asset, null);
                return missing(lang);
            }
            String json = new String(readAll(in), StandardCharsets.UTF_8);
            NgramLanguageModel model = parse(json, lang);
            if (!model.ready) {
                WordDictionary.logError("Language-model asset " + asset + " is empty or invalid", null);
                return missing(lang);
            }
            WordDictionary.logInfo("Loaded n-gram model " + asset
                    + " unigrams=" + model.unigrams.size()
                    + " bigrams=" + model.bigrams.size()
                    + " trigrams=" + model.trigrams.size());
            return model;
        } catch (Exception e) {
            WordDictionary.logError("Failed to load language-model asset " + asset, e);
            return missing(lang);
        } finally {
            if (in != null) {
                try { in.close(); } catch (Exception ignored) {}
            }
        }
    }

    int unigramCount(String word) {
        if (!ready || word == null) return 0;
        String key = norm(word);
        Integer n = unigrams.get(key);
        if (n != null) return n;
        Integer folded = unigrams.get(WordDictionary.fold(key));
        return folded == null ? 0 : folded;
    }

    List<String> nextAfter(String prev2, String prev) {
        List<String> out = new ArrayList<>();
        if (!ready) return out;
        append(out, trigram(prev2, prev));
        append(out, bigram(prev));
        return out;
    }

    List<String> bigram(String prev) {
        if (!ready || prev == null || prev.isEmpty()) return Collections.emptyList();
        String key = norm(prev);
        List<String> hit = bigrams.get(key);
        if (hit != null) return hit;
        hit = bigrams.get(WordDictionary.fold(key));
        return hit == null ? Collections.emptyList() : hit;
    }

    List<String> trigram(String prev2, String prev) {
        if (!ready || prev2 == null || prev2.isEmpty() || prev == null || prev.isEmpty()) {
            return Collections.emptyList();
        }
        String key = norm(prev2) + " " + norm(prev);
        List<String> hit = trigrams.get(key);
        if (hit != null) return hit;
        hit = trigrams.get(WordDictionary.fold(norm(prev2)) + " " + WordDictionary.fold(norm(prev)));
        return hit == null ? Collections.emptyList() : hit;
    }

    int unigramSize() {
        return unigrams.size();
    }

    int bigramSize() {
        return bigrams.size();
    }

    int trigramSize() {
        return trigrams.size();
    }

    private static void append(List<String> out, List<String> add) {
        if (add == null) return;
        for (String w : add) {
            if (w != null && !w.isEmpty() && !out.contains(w)) out.add(w);
        }
    }

    private static String norm(String word) {
        return word.toLowerCase(Locale.ROOT).trim();
    }

    static NgramLanguageModel parse(String json, String fallbackLang) {
        Object root = new JsonReader(json).parseValue();
        if (!(root instanceof Map)) return missing(fallbackLang);
        @SuppressWarnings("unchecked")
        Map<String, Object> obj = (Map<String, Object>) root;
        String lang = stringOf(obj.get("lang"), fallbackLang);
        Map<String, Integer> unigrams = readUnigrams(obj.get("unigrams"));
        Map<String, List<String>> bigrams = readNgrams(obj.get("bigrams"));
        Map<String, List<String>> trigrams = readNgrams(obj.get("trigrams"));
        boolean ready = !unigrams.isEmpty() && (!bigrams.isEmpty() || !trigrams.isEmpty());
        return new NgramLanguageModel(ready, lang, unigrams, bigrams, trigrams);
    }

    private static Map<String, Integer> readUnigrams(Object raw) {
        Map<String, Integer> out = new HashMap<>();
        if (!(raw instanceof List)) return out;
        for (Object row : (List<?>) raw) {
            if (!(row instanceof List) || ((List<?>) row).size() < 2) continue;
            List<?> pair = (List<?>) row;
            String word = stringOf(pair.get(0), "");
            int count = intOf(pair.get(1));
            if (word.isEmpty() || count <= 0) continue;
            String key = norm(word);
            out.put(key, count);
            String folded = WordDictionary.fold(key);
            if (!out.containsKey(folded)) out.put(folded, count);
        }
        return out;
    }

    private static Map<String, List<String>> readNgrams(Object raw) {
        Map<String, List<String>> out = new HashMap<>();
        if (!(raw instanceof Map)) return out;
        for (Map.Entry<?, ?> e : ((Map<?, ?>) raw).entrySet()) {
            String key = norm(String.valueOf(e.getKey()));
            if (key.isEmpty() || !(e.getValue() instanceof List)) continue;
            List<String> next = new ArrayList<>();
            for (Object row : (List<?>) e.getValue()) {
                String word = null;
                if (row instanceof List && !((List<?>) row).isEmpty()) {
                    word = stringOf(((List<?>) row).get(0), "");
                } else if (row instanceof String) {
                    word = (String) row;
                }
                if (word == null) continue;
                word = norm(word);
                if (!word.isEmpty() && !next.contains(word)) next.add(word);
            }
            if (!next.isEmpty()) {
                out.put(key, next);
                String folded = foldKey(key);
                if (!out.containsKey(folded)) out.put(folded, next);
            }
        }
        return out;
    }

    private static String foldKey(String key) {
        String[] parts = key.split(" ");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(WordDictionary.fold(parts[i]));
        }
        return sb.toString();
    }

    private static String stringOf(Object v, String fallback) {
        return v == null ? fallback : String.valueOf(v);
    }

    private static int intOf(Object v) {
        if (v instanceof Number) return ((Number) v).intValue();
        if (v == null) return 0;
        try {
            return Integer.parseInt(String.valueOf(v));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static InputStream open(Context context, String asset) throws Exception {
        if (context != null) {
            AssetManager assets = context.getAssets();
            return assets.open(asset);
        }
        return WordDictionary.class.getResourceAsStream("/" + asset);
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) >= 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    /** Tiny JSON reader for the model asset. Avoids org.json, which unit tests do not mock. */
    static final class JsonReader {
        private final String s;
        private int i;

        JsonReader(String s) {
            this.s = s == null ? "" : s;
        }

        Object parseValue() {
            skip();
            if (i >= s.length()) throw new IllegalArgumentException("empty json");
            char c = s.charAt(i);
            if (c == '{') return parseObject();
            if (c == '[') return parseArray();
            if (c == '"') return parseString();
            if (c == 't' || c == 'f' || c == 'n') return parseLiteral();
            return parseNumber();
        }

        private Map<String, Object> parseObject() {
            expect('{');
            Map<String, Object> map = new HashMap<>();
            skip();
            if (peek('}')) {
                i++;
                return map;
            }
            while (true) {
                skip();
                String key = parseString();
                skip();
                expect(':');
                Object value = parseValue();
                map.put(key, value);
                skip();
                if (peek('}')) {
                    i++;
                    return map;
                }
                expect(',');
            }
        }

        private List<Object> parseArray() {
            expect('[');
            List<Object> list = new ArrayList<>();
            skip();
            if (peek(']')) {
                i++;
                return list;
            }
            while (true) {
                list.add(parseValue());
                skip();
                if (peek(']')) {
                    i++;
                    return list;
                }
                expect(',');
            }
        }

        private String parseString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (c == '"') return sb.toString();
                if (c != '\\') {
                    sb.append(c);
                    continue;
                }
                if (i >= s.length()) break;
                char e = s.charAt(i++);
                switch (e) {
                    case '"':
                    case '\\':
                    case '/':
                        sb.append(e);
                        break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'u':
                        if (i + 4 > s.length()) throw new IllegalArgumentException("bad unicode");
                        int cp = Integer.parseInt(s.substring(i, i + 4), 16);
                        sb.append((char) cp);
                        i += 4;
                        break;
                    default:
                        sb.append(e);
                }
            }
            throw new IllegalArgumentException("unterminated string");
        }

        private Object parseNumber() {
            int start = i;
            if (peek('-')) i++;
            while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
            boolean frac = false;
            if (peek('.')) {
                frac = true;
                i++;
                while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
            }
            if (i < s.length() && (s.charAt(i) == 'e' || s.charAt(i) == 'E')) {
                frac = true;
                i++;
                if (peek('+') || peek('-')) i++;
                while (i < s.length() && Character.isDigit(s.charAt(i))) i++;
            }
            String raw = s.substring(start, i);
            if (raw.isEmpty() || raw.equals("-")) throw new IllegalArgumentException("bad number");
            if (frac) return Double.parseDouble(raw);
            long n = Long.parseLong(raw);
            if (n >= Integer.MIN_VALUE && n <= Integer.MAX_VALUE) return (int) n;
            return n;
        }

        private Object parseLiteral() {
            if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
            if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
            if (s.startsWith("null", i)) { i += 4; return null; }
            throw new IllegalArgumentException("bad literal");
        }

        private void skip() {
            while (i < s.length()) {
                char c = s.charAt(i);
                if (c == ' ' || c == '\n' || c == '\r' || c == '\t') i++;
                else break;
            }
        }

        private boolean peek(char c) {
            return i < s.length() && s.charAt(i) == c;
        }

        private void expect(char c) {
            skip();
            if (!peek(c)) throw new IllegalArgumentException("expected " + c + " at " + i);
            i++;
        }
    }
}

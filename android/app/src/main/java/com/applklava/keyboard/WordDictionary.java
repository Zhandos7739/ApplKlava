package com.applklava.keyboard;

import android.content.Context;
import android.content.res.AssetManager;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Lexicon for suggestions + next-letter boosts.
 * Completions are ranked by frequency, next-word uses bigrams/trigrams,
 * and typo correction yields to an exact dictionary word.
 */
public final class WordDictionary {

    public static final int KIND_TYPED = 0;
    public static final int KIND_COMPLETE = 1;
    public static final int KIND_CORRECT = 2;
    public static final int KIND_NEXT = 3;

    public static final class Suggestion {
        public final String word;
        public final int kind;

        public Suggestion(String word, int kind) {
            this.word = word;
            this.kind = kind;
        }
    }

    /** Extra slang kept, ranked after everyday frequency words. */
    private static final String[] RU_SLANG = {
            "норм", "нормас", "чет", "чё", "че", "чёта", "щас", "ща", "хз",
            "имхо", "лол", "кек", "рофл", "кринж", "имба", "го", "гоу", "пж", "плз", "плиз",
            "спс", "пасиб", "пасиба", "бро", "братан", "типа", "короч", "короче", "ваще",
            "вобщем", "ниче", "ничё", "пон", "ахах", "ахаха", "блин", "жесть", "кайф",
            "топ", "огонь", "вайб", "чилл", "треш", "онлайн", "оффлайн",
            "телега", "вотсап", "инста", "тикток", "ютуб", "жиза", "красава",
            "капец", "движ", "туса", "хайп", "чекни", "скинь"
    };

    private static final String[] EN_SLANG = {
            "lol", "lmao", "brb", "idk", "idc", "tbh", "imo", "imho", "rn",
            "fr", "ngl", "sus", "vibe", "vibes", "gonna", "wanna", "gotta",
            "kinda", "omg", "btw", "asap", "chill", "hype", "cringe"
    };

    private static final String[][] RU_BIGRAMS = {
            {"как", "дела"}, {"как", "ты"}, {"как", "жизнь"}, {"как", "сам"},
            {"что", "делаешь"}, {"что", "нового"}, {"что", "там"}, {"что", "случилось"},
            {"где", "ты"}, {"где", "мы"}, {"куда", "ты"},
            {"я", "дома"}, {"я", "занят"}, {"я", "занята"}, {"я", "тут"}, {"я", "здесь"},
            {"я", "хочу"}, {"я", "люблю"}, {"я", "думаю"}, {"я", "знаю"}, {"я", "могу"},
            {"я", "буду"}, {"я", "еду"}, {"я", "иду"}, {"я", "уже"}, {"я", "не"},
            {"скоро", "буду"}, {"уже", "еду"}, {"уже", "дома"}, {"на", "связи"},
            {"всё", "хорошо"}, {"все", "хорошо"}, {"всё", "норм"}, {"все", "норм"},
            {"доброе", "утро"}, {"добрый", "день"}, {"добрый", "вечер"}, {"спокойной", "ночи"},
            {"давай", "завтра"}, {"давай", "потом"}, {"давай", "встретимся"},
            {"напиши", "мне"}, {"напиши", "когда"}, {"позвоню", "позже"}, {"позвони", "мне"},
            {"не", "могу"}, {"не", "знаю"}, {"не", "надо"}, {"не", "сейчас"}, {"не", "получится"},
            {"через", "минуту"}, {"через", "час"}, {"через", "пять"},
            {"очень", "хорошо"}, {"очень", "плохо"}, {"очень", "нужно"},
            {"мне", "нужно"}, {"мне", "надо"}, {"мне", "кажется"},
            {"до", "встречи"}, {"без", "проблем"}, {"всё", "понял"}, {"все", "понял"},
            {"всё", "поняла"}, {"на", "работе"}, {"после", "работы"}, {"после", "обеда"},
            {"го", "гулять"}, {"го", "кино"}, {"го", "кушать"},
            {"чё", "как"}, {"че", "как"}, {"ну", "ладно"}, {"ну", "давай"},
            {"спасибо", "большое"}, {"большое", "спасибо"},
            {"извини", "пожалуйста"}, {"можно", "вопрос"},
            {"я", "тебя"}, {"жду", "тебя"}, {"люблю", "тебя"},
            {"добрый", "утро"}, {"с", "добрым"}, {"до", "завтра"},
            {"хорошего", "дня"}, {"хорошего", "вечера"},
            {"во", "сколько"}, {"во", "сколько"}, {"когда", "будешь"},
            {"ты", "где"}, {"ты", "дома"}, {"ты", "тут"},
            {"мы", "можем"}, {"давай", "созвонимся"},
            {"скинь", "адрес"}, {"скинь", "фото"}, {"перешли", "пожалуйста"},
            {"буду", "через"}, {"еду", "домой"}, {"уже", "выхожу"},
            {"подожди", "минуту"}, {"секунду", "подожди"},
            {"всё", "ок"}, {"все", "ок"}, {"ок", "давай"},
            {"да", "конечно"}, {"нет", "спасибо"},
            {"у", "меня"}, {"у", "тебя"}, {"у", "нас"},
            {"потому", "что"}, {"так", "что"}, {"для", "того"},
            {"в", "общем"}, {"на", "самом"}, {"к", "сожалению"},
            {"может", "быть"}, {"скорее", "всего"},
            {"сегодня", "вечером"}, {"завтра", "утром"}, {"в", "понедельник"},
            {"на", "выходных"}, {"после", "работы"},
            {"как", "обычно"}, {"как", "раз"},
            {"не", "забудь"}, {"не", "забудь"},
            {"напиши", "как"}, {"дай", "знать"},
            {"хорошего", "дня"}, {"удачи", "тебе"},
            {"я", "понял"}, {"я", "поняла"}, {"понял", "тебя"},
            {"все", "понятно"}, {"всё", "понятно"}
    };

    private static final String[][] EN_BIGRAMS = {
            {"how", "are"}, {"are", "you"}, {"what", "up"}, {"where", "are"},
            {"i", "am"}, {"i", "need"}, {"i", "want"}, {"i", "love"}, {"i", "think"},
            {"i", "know"}, {"i", "will"}, {"i", "can"}, {"i", "have"},
            {"see", "you"}, {"talk", "later"}, {"thank", "you"},
            {"good", "morning"}, {"good", "night"}, {"good", "evening"},
            {"let", "me"}, {"on", "my"}, {"at", "home"}, {"at", "work"},
            {"right", "now"}, {"call", "me"}, {"text", "me"}, {"be", "there"},
            {"see", "ya"}, {"of", "course"}, {"no", "problem"},
            {"sounds", "good"}, {"got", "it"}, {"on", "the"}, {"in", "the"},
            {"for", "the"}, {"to", "be"}, {"going", "to"}, {"want", "to"},
            {"need", "to"}, {"have", "to"}, {"a", "lot"}, {"don't", "know"},
            {"i'm", "sorry"}, {"excuse", "me"}, {"you're", "welcome"},
            {"nice", "to"}, {"meet", "you"}, {"how", "about"},
            {"what", "time"}, {"what", "do"}, {"can", "you"}, {"could", "you"},
            {"would", "you"}, {"let", "me"}, {"give", "me"},
            {"i", "don't"}, {"i", "can't"}, {"not", "sure"},
            {"see", "you"}, {"talk", "soon"}, {"take", "care"},
            {"have", "a"}, {"good", "day"}, {"this", "is"},
            {"there", "is"}, {"it", "is"}, {"that", "is"},
            {"we", "can"}, {"we", "should"}, {"let's", "go"}
    };

    private static final String[][] RU_TRIGRAMS = {
            {"как", "дела", "как"}, {"как", "ты", "там"}, {"как", "у", "тебя"},
            {"что", "ты", "делаешь"}, {"я", "не", "могу"}, {"я", "не", "знаю"},
            {"я", "уже", "еду"}, {"я", "уже", "дома"}, {"я", "скоро", "буду"},
            {"доброе", "утро", "как"}, {"спокойной", "ночи", "до"},
            {"напиши", "мне", "когда"}, {"давай", "завтра", "встретимся"},
            {"не", "могу", "сейчас"}, {"буду", "через", "час"},
            {"всё", "будет", "хорошо"}, {"все", "будет", "хорошо"},
            {"спасибо", "большое", "тебе"}, {"у", "меня", "всё"},
            {"на", "самом", "деле"}, {"для", "того", "чтобы"},
            {"потому", "что", "я"}, {"как", "раз", "хотел"},
            {"дай", "знать", "когда"}, {"хорошего", "дня", "тебе"},
            {"до", "встречи", "завтра"}, {"увидимся", "завтра", "вечером"},
            {"я", "тебя", "люблю"}, {"жду", "тебя", "дома"},
            {"скинь", "мне", "адрес"}, {"перезвони", "мне", "позже"},
            {"сейчас", "не", "могу"}, {"потом", "напишу", "тебе"}
    };

    private static final String[][] EN_TRIGRAMS = {
            {"how", "are", "you"}, {"what", "are", "you"}, {"where", "are", "you"},
            {"i", "am", "fine"}, {"i", "don't", "know"}, {"i", "need", "to"},
            {"thank", "you", "so"}, {"see", "you", "later"}, {"see", "you", "soon"},
            {"nice", "to", "meet"}, {"to", "meet", "you"}, {"let", "me", "know"},
            {"good", "morning", "how"}, {"talk", "to", "you"},
            {"on", "my", "way"}, {"at", "the", "moment"},
            {"i", "will", "be"}, {"can", "you", "please"},
            {"have", "a", "good"}, {"a", "good", "day"},
            {"i", "love", "you"}, {"what", "do", "you"},
            {"do", "you", "want"}, {"i", "want", "to"},
            {"going", "to", "be"}, {"not", "sure", "if"}
    };

    private static final String[] RU_NEIGHBORS = {
            "йцукенгшщзх",
            "фывапролджэ",
            "ячсмитьбю"
    };
    private static final String[] EN_NEIGHBORS = {
            "qwertyuiop",
            "asdfghjkl",
            "zxcvbnm"
    };

    private volatile Map<Character, Float> nextBoostRu = new HashMap<>();
    private volatile Map<Character, Float> nextBoostEn = new HashMap<>();
    private volatile Map<String, List<String>> nextRu = new HashMap<>();
    private volatile Map<String, List<String>> nextEn = new HashMap<>();
    private volatile Map<String, List<String>> triRu = new HashMap<>();
    private volatile Map<String, List<String>> triEn = new HashMap<>();
    private volatile Map<String, Integer> rankRu = new HashMap<>();
    private volatile Map<String, Integer> rankEn = new HashMap<>();
    private volatile String[] ruWords = new String[0];
    private volatile String[] enWords = new String[0];
    private volatile float maxBoostRu = 1f;
    private volatile float maxBoostEn = 1f;
    private final Object userLock = new Object();
    private Set<String> userRu = new HashSet<>();
    private Set<String> userEn = new HashSet<>();
    /** Folded spelling forms. A hit is never rewritten into another form. */
    private volatile FormIndex formsRu = FormIndex.missing();
    private volatile FormIndex formsEn = FormIndex.missing();
    /** Public-domain n-gram counts. Missing assets fall back to the hardcoded hints. */
    private volatile NgramLanguageModel modelRu = NgramLanguageModel.missing("ru");
    private volatile NgramLanguageModel modelEn = NgramLanguageModel.missing("en");
    /** prefix → next letter → weight, built once so a key tap does not rescan the lexicon. */
    private volatile Map<String, Map<Character, Float>> nextIndexRu = new HashMap<>();
    private volatile Map<String, Map<Character, Float>> nextIndexEn = new HashMap<>();
    private static final int NEXT_INDEX_PREFIX = 16;
    /** Folded prefix order and deletion map for the frequency lexicon. */
    private volatile SuggestIndex suggestRu;
    private volatile SuggestIndex suggestEn;
    /** Unigram bonus per lexicon row, filled after the n-gram model loads. */
    private volatile float[] uniBoostRu = new float[0];
    private volatile float[] uniBoostEn = new float[0];
    private volatile boolean loadFinished;
    private volatile Runnable onReady;

    public WordDictionary() {
        this(null, false, null);
    }

    public WordDictionary(Context context) {
        this(context, context != null, null);
    }

    public WordDictionary(Context context, Runnable onReady) {
        this(context, context != null, onReady);
    }

    /**
     * @param background when true, return immediately and load assets on a worker thread.
     *                   Until forms are ready, typing works and autocorrect does not rewrite.
     */
    public WordDictionary(Context context, boolean background, Runnable onReady) {
        this.onReady = onReady;
        seedBuiltin();
        if (background) {
            Thread worker = new Thread(() -> {
                try {
                    // Index the builtin lists first so early keys stay bounded
                    // while the packed form lists load.
                    SuggestIndex seedRu = SuggestIndex.build(ruWords);
                    SuggestIndex seedEn = SuggestIndex.build(enWords);
                    if (suggestRu == null) suggestRu = seedRu;
                    if (suggestEn == null) suggestEn = seedEn;
                    loadAll(context);
                } finally {
                    fireReady();
                }
            }, "klava-dictionary");
            worker.setDaemon(true);
            worker.start();
        } else {
            loadAll(context);
            fireReady();
        }
    }

    public void setOnReady(Runnable ready) {
        this.onReady = ready;
        if (loadFinished && ready != null) ready.run();
    }

    public boolean loadFinished() {
        return loadFinished;
    }

    private void seedBuiltin() {
        ruWords = unique(concat(LexiconRu.WORDS, RU_SLANG));
        enWords = unique(concat(LexiconEn.WORDS, EN_SLANG));
        Map<String, Integer> ranksRu = new HashMap<>();
        Map<String, Integer> ranksEn = new HashMap<>();
        fillRanks(ruWords, ranksRu);
        fillRanks(enWords, ranksEn);
        rankRu = ranksRu;
        rankEn = ranksEn;
        Map<Character, Float> boostRu = new HashMap<>();
        Map<Character, Float> boostEn = new HashMap<>();
        countLetters(ruWords, boostRu);
        countLetters(enWords, boostEn);
        nextBoostRu = boostRu;
        nextBoostEn = boostEn;
        Map<String, Map<Character, Float>> idxRu = new HashMap<>();
        Map<String, Map<Character, Float>> idxEn = new HashMap<>();
        indexNextLetters(ruWords, idxRu);
        indexNextLetters(enWords, idxEn);
        nextIndexRu = idxRu;
        nextIndexEn = idxEn;
        maxBoostRu = maxValue(boostRu);
        maxBoostEn = maxValue(boostEn);
        Map<String, List<String>> biRu = new HashMap<>();
        Map<String, List<String>> biEn = new HashMap<>();
        Map<String, List<String>> tgRu = new HashMap<>();
        Map<String, List<String>> tgEn = new HashMap<>();
        indexBigrams(RU_BIGRAMS, biRu);
        indexBigrams(EN_BIGRAMS, biEn);
        indexTrigrams(RU_TRIGRAMS, tgRu);
        indexTrigrams(EN_TRIGRAMS, tgEn);
        nextRu = biRu;
        nextEn = biEn;
        triRu = tgRu;
        triEn = tgEn;
        formsRu = FormIndex.missing();
        formsEn = FormIndex.missing();
        modelRu = NgramLanguageModel.missing("ru");
        modelEn = NgramLanguageModel.missing("en");
        // Leave the suggest index for the loader. Building it here would keep
        // the keyboard constructor on the UI thread.
        suggestRu = null;
        suggestEn = null;
        uniBoostRu = new float[0];
        uniBoostEn = new float[0];
    }

    private void loadAll(Context context) {
        String[] loadedRu = unique(concat(loadWords(context, "lexicon_ru.txt", LexiconRu.WORDS), RU_SLANG));
        String[] loadedEn = unique(concat(loadWords(context, "lexicon_en.txt", LexiconEn.WORDS), EN_SLANG));
        // Build the 40k-word suggest index while the packed form lists load.
        final SuggestIndex[] builtRu = new SuggestIndex[1];
        final SuggestIndex[] builtEn = new SuggestIndex[1];
        Thread ruIndex = startIndexBuild(loadedRu, builtRu, "klava-suggest-ru");
        Thread enIndex = startIndexBuild(loadedEn, builtEn, "klava-suggest-en");
        // Full spelling lists. Do not fall back to the short frequency lexicon:
        // a missing form would then be treated as a typo and rewritten.
        FormIndex loadedFormsRu = FormIndex.load(context, "forms_ru.txt", 1_200_000,
                "меня", "меняет", "словарем", "словарями", "вообще-то", "какая-то");
        FormIndex loadedFormsEn = FormIndex.load(context, "forms_en.txt", 300_000, "their", "receive");
        if (!loadedFormsRu.ready) {
            logError("Russian form list is not loaded; autocorrect will leave typed words unchanged", null);
        }
        if (!loadedFormsEn.ready) {
            logError("English form list is not loaded; autocorrect will leave typed words unchanged", null);
        }
        Map<String, Integer> ranksRu = new HashMap<>();
        Map<String, Integer> ranksEn = new HashMap<>();
        fillRanks(loadedRu, ranksRu);
        fillRanks(loadedEn, ranksEn);
        Map<Character, Float> boostRu = new HashMap<>();
        Map<Character, Float> boostEn = new HashMap<>();
        countLetters(loadedRu, boostRu);
        countLetters(loadedEn, boostEn);
        Map<String, Map<Character, Float>> idxRu = new HashMap<>();
        Map<String, Map<Character, Float>> idxEn = new HashMap<>();
        indexNextLetters(loadedRu, idxRu);
        indexNextLetters(loadedEn, idxEn);
        Map<String, List<String>> biRu = new HashMap<>();
        Map<String, List<String>> biEn = new HashMap<>();
        Map<String, List<String>> tgRu = new HashMap<>();
        Map<String, List<String>> tgEn = new HashMap<>();
        indexBigrams(RU_BIGRAMS, biRu);
        indexBigrams(EN_BIGRAMS, biEn);
        indexTrigrams(RU_TRIGRAMS, tgRu);
        indexTrigrams(EN_TRIGRAMS, tgEn);
        NgramLanguageModel loadedModelRu = NgramLanguageModel.load(context, "ngram_ru.json", "ru");
        NgramLanguageModel loadedModelEn = NgramLanguageModel.load(context, "ngram_en.json", "en");
        if (!loadedModelRu.ready) {
            logError("Russian n-gram model did not load; next-word hints use the built-in fallback", null);
        }
        if (!loadedModelEn.ready) {
            logError("English n-gram model did not load; next-word hints use the built-in fallback", null);
        }
        rankRu = ranksRu;
        rankEn = ranksEn;
        nextBoostRu = boostRu;
        nextBoostEn = boostEn;
        nextIndexRu = idxRu;
        nextIndexEn = idxEn;
        maxBoostRu = maxValue(boostRu);
        maxBoostEn = maxValue(boostEn);
        nextRu = biRu;
        nextEn = biEn;
        triRu = tgRu;
        triEn = tgEn;
        modelRu = loadedModelRu;
        modelEn = loadedModelEn;
        SuggestIndex loadedSuggestRu = finishIndexBuild(ruIndex, builtRu, loadedRu);
        SuggestIndex loadedSuggestEn = finishIndexBuild(enIndex, builtEn, loadedEn);
        uniBoostRu = unigramBoosts(loadedRu, loadedModelRu);
        uniBoostEn = unigramBoosts(loadedEn, loadedModelEn);
        // Swap lexicon and suggest index together so a key tap never mixes snapshots.
        ruWords = loadedRu;
        enWords = loadedEn;
        suggestRu = loadedSuggestRu;
        suggestEn = loadedSuggestEn;
        // Publish forms last so formsReady implies the rest of the snapshot is visible.
        formsRu = loadedFormsRu;
        formsEn = loadedFormsEn;
    }

    private static Thread startIndexBuild(String[] words, SuggestIndex[] out, String name) {
        Thread t = new Thread(() -> out[0] = SuggestIndex.build(words), name);
        t.setDaemon(true);
        t.start();
        return t;
    }

    private static SuggestIndex finishIndexBuild(Thread thread, SuggestIndex[] out, String[] words) {
        try {
            thread.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return out[0] != null ? out[0] : SuggestIndex.build(words);
    }

    private static float[] unigramBoosts(String[] words, NgramLanguageModel model) {
        float[] out = new float[words.length];
        if (model == null) return out;
        for (int i = 0; i < words.length; i++) {
            int uni = model.unigramCount(words[i]);
            if (uni > 0) out[i] = Math.min(2.4f, 0.35f * (float) Math.log1p(uni));
        }
        return out;
    }

    /** True when a space-bar correction can be computed without scanning the lexicon. */
    public boolean lookupFast(boolean english) {
        SuggestIndex index = english ? suggestEn : suggestRu;
        String[] words = english ? enWords : ruWords;
        return index != null && words != null && index.words == words;
    }

    private void fireReady() {
        loadFinished = true;
        Runnable ready = onReady;
        if (ready != null) ready.run();
    }

    public boolean languageModelReady(boolean english) {
        NgramLanguageModel model = english ? modelEn : modelRu;
        return model != null && model.ready;
    }

    public int wordCount(boolean english) {
        String[] words = english ? enWords : ruWords;
        return words == null ? 0 : words.length;
    }

    public boolean formsReady(boolean english) {
        FormIndex forms = english ? formsEn : formsRu;
        return forms != null && forms.ready;
    }

    public int formCount(boolean english) {
        FormIndex forms = english ? formsEn : formsRu;
        return forms == null ? 0 : forms.size;
    }

    public boolean contains(String word, boolean english) {
        if (word == null) return false;
        // Fail closed: if the spelling list did not load, treat the token as known
        // so space and suggestions do not rewrite it.
        if (!formsReady(english)) return true;
        String s = fold(word.toLowerCase(Locale.ROOT).trim());
        Map<String, Integer> ranks = english ? rankEn : rankRu;
        if (ranks != null && ranks.containsKey(word.toLowerCase(Locale.ROOT).trim())) return true;
        if (hasForm(word.toLowerCase(Locale.ROOT).trim(), english)) return true;
        return (ranks != null && ranks.containsKey(s)) || findExact(word, english) != null;
    }

    private boolean hasForm(String word, boolean english) {
        FormIndex forms = english ? formsEn : formsRu;
        return forms != null && forms.ready && forms.containsFolded(word);
    }

    private static String[] loadWords(Context context, String asset, String[] fallback) {
        List<String> lines = readLines(context, asset);
        if (lines.isEmpty()) {
            logError("Frequency lexicon " + asset + " did not load; suggestions use the short built-in list", null);
            return fallback;
        }
        return lines.toArray(new String[0]);
    }

    private static List<String> readLines(Context context, String asset) {
        List<String> out = new ArrayList<>();
        InputStream in = null;
        try {
            if (context != null) {
                AssetManager assets = context.getAssets();
                in = assets.open(asset);
            } else {
                in = WordDictionary.class.getResourceAsStream("/" + asset);
            }
            if (in == null) {
                logError("Missing dictionary asset " + asset, null);
                return out;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                String w = line.trim().toLowerCase(Locale.ROOT);
                if (!w.isEmpty()) out.add(w);
            }
            reader.close();
        } catch (Exception e) {
            logError("Failed to read dictionary asset " + asset, e);
            return out;
        }
        return out;
    }

    static void logError(String message, Throwable error) {
        try {
            if (error != null) android.util.Log.e("ApplKlavaDict", message, error);
            else android.util.Log.e("ApplKlavaDict", message);
        } catch (Throwable ignored) {
            System.err.println("ApplKlavaDict: " + message);
            if (error != null) error.printStackTrace();
        }
    }

    static void logInfo(String message) {
        try {
            android.util.Log.i("ApplKlavaDict", message);
        } catch (Throwable ignored) {
            System.err.println("ApplKlavaDict: " + message);
        }
    }

    /** Replace the in-memory custom dictionary used by suggestions. */
    public void setUserWords(Iterable<String> words) {
        Set<String> nextRu = new HashSet<>();
        Set<String> nextEn = new HashSet<>();
        if (words != null) {
            for (String raw : words) {
                String n = UserLexicon.normalize(raw);
                if (n.isEmpty()) continue;
                if (UserLexicon.isEnglish(n)) nextEn.add(n);
                else nextRu.add(n);
            }
        }
        synchronized (userLock) {
            userRu = nextRu;
            userEn = nextEn;
        }
    }

    public boolean isUserWord(String word, boolean english) {
        if (word == null) return false;
        String n = UserLexicon.normalize(word);
        if (n.isEmpty()) return false;
        synchronized (userLock) {
            return (english ? userEn : userRu).contains(n);
        }
    }

    /** Snapshot so a suggestion worker can read user words without holding the lock. */
    private String[] userWordsSnapshot(boolean english) {
        synchronized (userLock) {
            Set<String> src = english ? userEn : userRu;
            return src.toArray(new String[src.size()]);
        }
    }

    private static String[] concat(String[] a, String[] b) {
        String[] out = new String[a.length + b.length];
        System.arraycopy(a, 0, out, 0, a.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    private static String[] unique(String[] src) {
        Set<String> seen = new HashSet<>();
        List<String> out = new ArrayList<>();
        for (String w : src) {
            if (w == null) continue;
            String s = w.toLowerCase(Locale.ROOT).trim();
            if (s.isEmpty() || !seen.add(s)) continue;
            out.add(s);
        }
        return out.toArray(new String[0]);
    }

    private static void fillRanks(String[] words, Map<String, Integer> into) {
        for (int i = 0; i < words.length; i++) {
            into.put(words[i], i);
            String folded = fold(words[i]);
            if (!into.containsKey(folded)) into.put(folded, i);
        }
    }

    private static void indexBigrams(String[][] pairs, Map<String, List<String>> into) {
        for (String[] p : pairs) {
            if (p.length < 2) continue;
            addHint(into, p[0].toLowerCase(Locale.ROOT), p[1].toLowerCase(Locale.ROOT));
        }
    }

    private static void indexTrigrams(String[][] triples, Map<String, List<String>> into) {
        for (String[] t : triples) {
            if (t.length < 3) continue;
            String key = t[0].toLowerCase(Locale.ROOT) + " " + t[1].toLowerCase(Locale.ROOT);
            addHint(into, key, t[2].toLowerCase(Locale.ROOT));
        }
    }

    private static void addHint(Map<String, List<String>> into, String key, String next) {
        List<String> list = into.get(key);
        if (list == null) {
            list = new ArrayList<>();
            into.put(key, list);
        }
        if (!list.contains(next)) list.add(next);
    }

    private static void countLetters(String[] words, Map<Character, Float> into) {
        for (String w : words) {
            for (int i = 0; i < w.length(); i++) {
                char c = w.charAt(i);
                if (Character.isLetter(c)) {
                    into.put(c, into.getOrDefault(c, 0f) + 1f);
                }
            }
        }
    }

    private static float maxValue(Map<Character, Float> m) {
        float max = 1f;
        for (float v : m.values()) if (v > max) max = v;
        return max;
    }

    public float letterBoost(char ch, boolean english) {
        Map<Character, Float> m = english ? nextBoostEn : nextBoostRu;
        float max = english ? maxBoostEn : maxBoostRu;
        if (m == null || max <= 0f) return 0f;
        return m.getOrDefault(Character.toLowerCase(ch), 0f) / max;
    }

    /**
     * Next-letter boosts for one prefix, computed once per tap.
     * Keys are lowercase letters; values are 0..1.
     */
    public Map<Character, Float> nextLetterBoostMap(String prefix, boolean english) {
        if (prefix == null) prefix = "";
        prefix = prefix.toLowerCase(Locale.ROOT);
        String foldedPrefix = fold(prefix);
        Map<Character, Float> raw = new HashMap<>();
        float total = 0f;
        if (foldedPrefix.length() <= NEXT_INDEX_PREFIX) {
            Map<String, Map<Character, Float>> index = english ? nextIndexEn : nextIndexRu;
            Map<Character, Float> row = index == null ? null : index.get(foldedPrefix);
            if (row != null) {
                for (Map.Entry<Character, Float> e : row.entrySet()) {
                    float w = e.getValue();
                    raw.put(e.getKey(), raw.getOrDefault(e.getKey(), 0f) + w);
                    total += w;
                }
            }
        } else {
            String[] words = english ? enWords : ruWords;
            if (words != null) {
                for (String w : words) {
                    total += addNextWeight(raw, w, prefix, foldedPrefix);
                }
            }
        }
        for (String w : userWordsSnapshot(english)) {
            total += addNextWeight(raw, w, prefix, foldedPrefix);
        }
        Map<Character, Float> folded = new HashMap<>();
        if (total <= 0f) return folded;
        for (Map.Entry<Character, Float> e : raw.entrySet()) {
            char key = foldChar(e.getKey());
            folded.put(key, folded.getOrDefault(key, 0f) + e.getValue());
        }
        Map<Character, Float> out = new HashMap<>();
        for (Map.Entry<Character, Float> e : folded.entrySet()) {
            out.put(e.getKey(), e.getValue() / total);
        }
        return out;
    }

    private static float addNextWeight(Map<Character, Float> raw, String word,
                                       String prefix, String foldedPrefix) {
        String folded = fold(word);
        boolean match = word.startsWith(prefix) || folded.startsWith(foldedPrefix);
        if (!match) return 0f;
        int plen = prefix.length();
        if (word.length() <= plen && folded.length() <= plen) return 0f;
        char next = word.length() > plen ? word.charAt(plen) : folded.charAt(Math.min(plen, folded.length() - 1));
        float wgt = 1f / (1f + Math.max(0, word.length() - plen));
        char key = Character.toLowerCase(next);
        raw.put(key, raw.getOrDefault(key, 0f) + wgt);
        return wgt;
    }

    /** Next-letter probability given current prefix (0..1-ish, independent of lexicon size). */
    public float nextLetterBoost(String prefix, char candidate, boolean english) {
        if (prefix == null) prefix = "";
        prefix = prefix.toLowerCase(Locale.ROOT);
        String foldedPrefix = fold(prefix);
        char want = Character.toLowerCase(candidate);
        char wantFold = foldChar(want);
        float hit = 0f;
        float total = 0f;
        if (foldedPrefix.length() <= NEXT_INDEX_PREFIX) {
            Map<String, Map<Character, Float>> index = english ? nextIndexEn : nextIndexRu;
            float[] fromPrefix = sumNext(index == null ? null : index.get(foldedPrefix), want, wantFold);
            hit += fromPrefix[0];
            total += fromPrefix[1];
        } else {
            String[] words = english ? enWords : ruWords;
            if (words != null) {
                for (String w : words) {
                    float[] acc = accumulateNext(w, prefix, foldedPrefix, want, wantFold);
                    hit += acc[0];
                    total += acc[1];
                }
            }
        }
        for (String w : userWordsSnapshot(english)) {
            float[] acc = accumulateNext(w, prefix, foldedPrefix, want, wantFold);
            hit += acc[0];
            total += acc[1];
        }
        if (total <= 0f) return 0f;
        return hit / total;
    }

    private static void indexNextLetters(String[] words, Map<String, Map<Character, Float>> into) {
        for (String w : words) {
            String folded = fold(w);
            int limit = Math.min(folded.length() - 1, NEXT_INDEX_PREFIX);
            for (int len = 0; len <= limit; len++) {
                addNextWeight(into, folded.substring(0, len), folded.charAt(len), folded.length() - len);
            }
        }
    }

    private static void addNextWeight(Map<String, Map<Character, Float>> into, String prefix,
                                      char next, int remaining) {
        Map<Character, Float> row = into.get(prefix);
        if (row == null) {
            row = new HashMap<>();
            into.put(prefix, row);
        }
        char key = Character.toLowerCase(next);
        float wgt = 1f / (1f + Math.max(0, remaining));
        row.put(key, row.getOrDefault(key, 0f) + wgt);
    }

    private static float[] sumNext(Map<Character, Float> row, char want, char wantFold) {
        if (row == null || row.isEmpty()) return new float[]{0f, 0f};
        float hit = 0f;
        float total = 0f;
        for (Map.Entry<Character, Float> e : row.entrySet()) {
            float wgt = e.getValue();
            total += wgt;
            char next = e.getKey();
            if (next == want || foldChar(next) == wantFold) hit += wgt;
        }
        return new float[]{hit, total};
    }

    private static float[] accumulateNext(String w, String prefix, String foldedPrefix,
                                          char want, char wantFold) {
        String f = fold(w);
        boolean match = w.startsWith(prefix) || f.startsWith(foldedPrefix);
        if (!match) return new float[]{0f, 0f};
        int plen = prefix.length();
        if (w.length() <= plen && f.length() <= plen) return new float[]{0f, 0f};
        char next = w.length() > plen ? w.charAt(plen) : f.charAt(Math.min(plen, f.length() - 1));
        float wgt = 1f / (1f + Math.max(0, w.length() - plen));
        float hit = (next == want || foldChar(next) == wantFold) ? wgt : 0f;
        return new float[]{hit, wgt};
    }

    public List<String> suggestions(String prefix, String sentenceBefore, boolean english, int limit) {
        List<String> out = new ArrayList<>();
        for (Suggestion s : suggestDetailed(prefix, sentenceBefore, english, limit)) {
            out.add(s.word);
        }
        return out;
    }

    /**
     * Suggestions using full sentence before cursor.
     * Empty prefix → next-word. Partial prefix → frequency-ranked completions.
     * Unknown token → typo correction, unless the typed token is already a word.
     */
    public List<Suggestion> suggestDetailed(String prefix, String sentenceBefore, boolean english, int limit) {
        List<Suggestion> out = new ArrayList<>();
        if (limit <= 0) return out;

        String typedRaw = prefix == null ? "" : prefix;
        String cur = typedRaw.toLowerCase(Locale.ROOT);
        String prev = previousWord(sentenceBefore);
        String prev2 = previousWordBefore(sentenceBefore, prev, cur);

        if (cur.isEmpty()) {
            addNextWords(out, prev2, prev, english, limit);
            return out;
        }

        boolean exact = isExactWord(cur, english);
        List<Scored> scored = new ArrayList<>();
        String[] words = english ? enWords : ruWords;
        Map<String, Integer> ranks = english ? rankEn : rankRu;
        List<String> context = contextHints(prev2, prev, english);
        if (words == null) words = new String[0];
        if (ranks == null) ranks = new HashMap<>();
        SuggestIndex index = english ? suggestEn : suggestRu;
        String foldedCur = fold(cur);
        float[] uniBoost = english ? uniBoostEn : uniBoostRu;

        if (index != null && index.words == words) {
            boolean[] marked = new boolean[words.length];
            index.markPrefix(foldedCur, marked);
            if (!exact && cur.length() >= 2) {
                index.markTypoCandidates(foldedCur, marked);
            }
            for (int i = 0; i < words.length; i++) {
                if (!marked[i]) continue;
                String w = words[i];
                String foldedWord = index.folded[i];
                if (w.equals(cur) || foldedWord.equals(foldedCur)) continue;
                boolean prefixHit = w.startsWith(cur) || foldedWord.startsWith(foldedCur);
                float score = prefixHit
                        ? scorePrefix(cur, w, i, ranks, context, uniBoost, english, foldedWord)
                        : scoreCandidate(cur, w, ranks, context, english, exact);
                if (score > 0f) scored.add(new Scored(w, score, prefixHit ? KIND_COMPLETE : kindFor(cur, w, exact)));
            }
        } else {
            for (String w : words) {
                if (w.equals(cur) || fold(w).equals(fold(cur))) continue;
                float score = scoreCandidate(cur, w, ranks, context, english, exact);
                if (score > 0f) scored.add(new Scored(w, score, kindFor(cur, w, exact)));
            }
        }
        for (String w : userWordsSnapshot(english)) {
            if (w.equals(cur) || fold(w).equals(fold(cur))) continue;
            float score = scoreCandidate(cur, w, ranks, context, english, exact);
            if (score > 0f) scored.add(new Scored(w, score + 1.4f, kindFor(cur, w, exact)));
        }
        scored.sort((a, b) -> Float.compare(b.score, a.score));

        if (exact) {
            // Keep the letters the user actually typed, including capitals and ё.
            out.add(new Suggestion(typedRaw.isEmpty() ? cur : typedRaw, KIND_TYPED));
        }

        Set<String> seen = new HashSet<>();
        if (exact) seen.add(cur);
        for (Scored sc : scored) {
            if (out.size() >= limit) break;
            if (!seen.add(sc.word)) continue;
            out.add(new Suggestion(matchCase(typedRaw, sc.word), sc.kind));
        }

        // Exact finished word: keep it, then offer the next word for this sentence.
        if (exact && out.size() < limit) {
            List<Suggestion> nxt = new ArrayList<>();
            addNextWords(nxt, prev, cur, english, limit);
            for (Suggestion s : nxt) {
                if (out.size() >= limit) break;
                boolean dup = false;
                for (Suggestion e : out) {
                    if (e.word.equals(s.word)) { dup = true; break; }
                }
                if (!dup) out.add(s);
            }
        }

        if (out.isEmpty()) {
            addNextWords(out, prev2, prev, english, limit);
        }
        return out;
    }

    private void addNextWords(List<Suggestion> out, String prev2, String prev, boolean english, int limit) {
        Set<String> seen = new HashSet<>();
        List<String> tri = trigramHints(prev2, prev, english);
        if (tri != null) {
            for (String w : tri) {
                if (out.size() >= limit) return;
                if (seen.add(w)) out.add(new Suggestion(w, KIND_NEXT));
            }
        }
        List<String> bi = bigramHints(prev, english);
        if (bi != null) {
            for (String w : bi) {
                if (out.size() >= limit) return;
                if (seen.add(w)) out.add(new Suggestion(w, KIND_NEXT));
            }
        }
        String[] seed = english
                ? new String[]{"i", "thanks", "ok", "please", "later", "yes"}
                : new String[]{"я", "хорошо", "спасибо", "давай", "привет", "ок"};
        for (String s : seed) {
            if (out.size() >= limit) return;
            if (seen.add(s)) out.add(new Suggestion(s, KIND_NEXT));
        }
    }

    private List<String> contextHints(String prev2, String prev, boolean english) {
        List<String> out = new ArrayList<>();
        List<String> tri = trigramHints(prev2, prev, english);
        if (tri != null) out.addAll(tri);
        List<String> bi = bigramHints(prev, english);
        if (bi != null) {
            for (String w : bi) if (!out.contains(w)) out.add(w);
        }
        return out;
    }

    private List<String> bigramHints(String prev, boolean english) {
        if (prev == null || prev.isEmpty()) return null;
        List<String> merged = new ArrayList<>();
        Map<String, List<String>> m = english ? nextEn : nextRu;
        List<String> hit = m == null ? null : m.get(prev);
        if (hit == null && m != null) hit = m.get(fold(prev));
        // Keep the small conversational table, then add trained continuations.
        appendHints(merged, hit);
        NgramLanguageModel model = english ? modelEn : modelRu;
        if (model != null) appendHints(merged, model.bigram(prev));
        return merged.isEmpty() ? null : merged;
    }

    private List<String> trigramHints(String prev2, String prev, boolean english) {
        if (prev2 == null || prev2.isEmpty() || prev == null || prev.isEmpty()) return null;
        List<String> merged = new ArrayList<>();
        Map<String, List<String>> m = english ? triEn : triRu;
        List<String> hit = m == null ? null : m.get(prev2 + " " + prev);
        if (hit == null && m != null) hit = m.get(fold(prev2) + " " + fold(prev));
        appendHints(merged, hit);
        NgramLanguageModel model = english ? modelEn : modelRu;
        if (model != null) appendHints(merged, model.trigram(prev2, prev));
        return merged.isEmpty() ? null : merged;
    }

    private static void appendHints(List<String> into, List<String> add) {
        if (add == null) return;
        for (String w : add) {
            if (w == null || w.isEmpty() || into.contains(w)) continue;
            into.add(w);
        }
    }

    /** Same completion score as {@link #scoreCandidate}, using precomputed folds and unigrams. */
    private float scorePrefix(String typed, String candidate, int index, Map<String, Integer> ranks,
                              List<String> context, float[] uniBoost, boolean english, String foldedWord) {
        int rank = ranks.containsKey(candidate) ? ranks.get(candidate) : 2000;
        if (isUserWord(candidate, english)) rank = 0;
        float freq = 8f / (1f + rank / 80f);
        float score = 8f + freq + 2f / (1f + candidate.length() - typed.length());
        if (context != null) {
            for (int i = 0; i < context.size(); i++) {
                String hint = context.get(i);
                if (candidate.equals(hint) || foldedWord.equals(fold(hint))) {
                    score += i < 2 ? 6.5f : 4.0f;
                    break;
                }
            }
        }
        if (uniBoost != null && index < uniBoost.length) score += uniBoost[index];
        if (candidate.length() <= 6) score += 0.15f;
        return score;
    }

    private float scoreCandidate(String typed, String candidate, Map<String, Integer> ranks,
                                 List<String> context, boolean english, boolean exactTyped) {
        float score = 0f;
        boolean prefixHit = candidate.startsWith(typed) || fold(candidate).startsWith(fold(typed));
        int rank = ranks.containsKey(candidate) ? ranks.get(candidate) : 2000;
        if (isUserWord(candidate, english)) rank = 0;
        float freq = 8f / (1f + rank / 80f);

        if (prefixHit) {
            // Frequent completions stay ahead. A rare longer word must not beat
            // a one-letter correction of a common word («thier» → «their», not «thierry»).
            score = 8f + freq + 2f / (1f + candidate.length() - typed.length());
        } else if (!exactTyped && typed.length() >= 2) {
            int dist = editDistance(fold(typed), fold(candidate), 2);
            if (dist < 0) return 0f;
            if (dist == 1) score = 14f + freq * 0.7f;
            else if (dist == 2 && typed.length() >= 4) score = 6.2f + freq * 0.35f;
            else return 0f;
            score -= Math.abs(candidate.length() - typed.length()) * 0.4f;
            if (dist == 1 && isNeighborTypo(typed, candidate, english)) score += 2.2f;
            if (isAdjacentSwap(fold(typed), fold(candidate))) score += 2.6f;
            // Prefer corrections of similar length that keep the first letter.
            if (!typed.isEmpty() && !candidate.isEmpty()
                    && foldChar(typed.charAt(0)) == foldChar(candidate.charAt(0))) {
                score += 0.8f;
            }
        } else {
            return 0f;
        }

        if (context != null) {
            for (int i = 0; i < context.size(); i++) {
                String hint = context.get(i);
                if (candidate.equals(hint) || fold(candidate).equals(fold(hint))) {
                    score += i < 2 ? 6.5f : 4.0f;
                    break;
                }
            }
        }
        // Model counts may raise a fitting candidate. They never replace a known form:
        // exact tokens are kept by suggestDetailed before this score is used for ranking.
        NgramLanguageModel model = english ? modelEn : modelRu;
        int uni = model == null ? 0 : model.unigramCount(candidate);
        if (uni > 0) {
            score += Math.min(2.4f, 0.35f * (float) Math.log1p(uni));
        }
        if (candidate.length() <= 6) score += 0.15f;
        return score;
    }

    private static int kindFor(String typed, String candidate, boolean exactTyped) {
        if (candidate.startsWith(typed) || fold(candidate).startsWith(fold(typed))) {
            return KIND_COMPLETE;
        }
        return exactTyped ? KIND_COMPLETE : KIND_CORRECT;
    }

    private boolean isExactWord(String cur, boolean english) {
        if (cur == null || cur.isEmpty()) return false;
        if (!formsReady(english)) return true;
        if (findExact(cur, english) != null) return true;
        return false;
    }

    private String findExact(String cur, boolean english) {
        if (isUserWord(cur, english)) return cur;
        if (hasForm(cur, english)) return cur;
        Map<String, Integer> ranks = english ? rankEn : rankRu;
        if (ranks != null && ranks.containsKey(cur)) return cur;
        String f = fold(cur);
        if (ranks != null && ranks.containsKey(f)) return f;
        if (isUserWord(f, english)) return f;
        return null;
    }

    /** True when the only difference is two neighboring letters swapped. */
    static boolean isAdjacentSwap(String typed, String candidate) {
        if (typed == null || candidate == null || typed.length() != candidate.length()) return false;
        int first = -1;
        for (int i = 0; i < typed.length(); i++) {
            if (typed.charAt(i) == candidate.charAt(i)) continue;
            if (first < 0) {
                first = i;
                continue;
            }
            if (i != first + 1) return false;
            return typed.charAt(first) == candidate.charAt(i)
                    && typed.charAt(i) == candidate.charAt(first)
                    && allEqualAfter(typed, candidate, i + 1);
        }
        return false;
    }

    private static boolean allEqualAfter(String a, String b, int from) {
        for (int i = from; i < a.length(); i++) {
            if (a.charAt(i) != b.charAt(i)) return false;
        }
        return true;
    }

    private boolean isNeighborTypo(String typed, String candidate, boolean english) {
        if (typed.length() != candidate.length()) return false;
        int diffs = 0;
        int idx = -1;
        for (int i = 0; i < typed.length(); i++) {
            if (foldChar(typed.charAt(i)) != foldChar(candidate.charAt(i))) {
                diffs++;
                idx = i;
                if (diffs > 1) return false;
            }
        }
        if (diffs != 1 || idx < 0) return false;
        return neighbors(typed.charAt(idx), candidate.charAt(idx), english);
    }

    private static boolean neighbors(char a, char b, boolean english) {
        a = foldChar(Character.toLowerCase(a));
        b = foldChar(Character.toLowerCase(b));
        String[] rows = english ? EN_NEIGHBORS : RU_NEIGHBORS;
        int ar = -1, ac = -1, br = -1, bc = -1;
        for (int r = 0; r < rows.length; r++) {
            int ia = rows[r].indexOf(a);
            int ib = rows[r].indexOf(b);
            if (ia >= 0) { ar = r; ac = ia; }
            if (ib >= 0) { br = r; bc = ib; }
        }
        if (ar < 0 || br < 0) return false;
        return Math.abs(ar - br) <= 1 && Math.abs(ac - bc) <= 1;
    }

    /** Last completed word before the current (possibly partial) token. */
    public static String previousWord(String sentenceBefore) {
        if (sentenceBefore == null || sentenceBefore.isEmpty()) return "";
        String s = sentenceBefore;
        int end = s.length() - 1;
        while (end >= 0 && isWordChar(s.charAt(end))) end--;
        while (end >= 0 && !isWordChar(s.charAt(end))) end--;
        if (end < 0) return "";
        int start = end;
        while (start >= 0 && isWordChar(s.charAt(start))) start--;
        return s.substring(start + 1, end + 1).toLowerCase(Locale.ROOT);
    }

    static String previousWordBefore(String sentenceBefore, String prev, String currentPrefix) {
        if (sentenceBefore == null || sentenceBefore.isEmpty() || prev == null || prev.isEmpty()) {
            return "";
        }
        String s = sentenceBefore;
        int end = s.length() - 1;
        if (currentPrefix != null && !currentPrefix.isEmpty()) {
            while (end >= 0 && isWordChar(s.charAt(end))) end--;
        }
        while (end >= 0 && !isWordChar(s.charAt(end))) end--;
        // skip the previous word itself
        while (end >= 0 && isWordChar(s.charAt(end))) end--;
        while (end >= 0 && !isWordChar(s.charAt(end))) end--;
        if (end < 0) return "";
        int start = end;
        while (start >= 0 && isWordChar(s.charAt(start))) start--;
        return s.substring(start + 1, end + 1).toLowerCase(Locale.ROOT);
    }

    static boolean isWordChar(char c) {
        return Character.isLetter(c) || c == '\'' || c == '-' || c == 'ё' || c == 'Ё';
    }

    /** Copy typed capitalization onto a suggestion so «Мороз» is not rewritten as «мороз». */
    static String matchCase(String typed, String suggestion) {
        if (suggestion == null || suggestion.isEmpty()) return suggestion;
        if (typed == null || typed.isEmpty()) return suggestion;
        boolean typedUpper = true;
        boolean hasLetter = false;
        for (int i = 0; i < typed.length(); i++) {
            char c = typed.charAt(i);
            if (!Character.isLetter(c) && c != 'ё' && c != 'Ё') continue;
            hasLetter = true;
            if (!Character.isUpperCase(c) && c != 'Ё') {
                typedUpper = false;
                break;
            }
        }
        if (hasLetter && typedUpper && typed.length() > 1) {
            return suggestion.toUpperCase(Locale.ROOT);
        }
        char first = typed.charAt(0);
        if (Character.isUpperCase(first) || first == 'Ё') {
            char head = suggestion.charAt(0);
            char raised = head == 'ё' ? 'Ё' : Character.toUpperCase(head);
            if (raised == head) return suggestion;
            return raised + suggestion.substring(1);
        }
        return suggestion;
    }

    static String fold(String s) {
        if (s == null) return "";
        return s.replace('ё', 'е').replace('Ё', 'е');
    }

    static char foldChar(char c) {
        if (c == 'ё' || c == 'Ё') return 'е';
        return Character.toLowerCase(c);
    }

    /**
     * Damerau-Levenshtein capped at maxDist. Adjacent swaps cost 1,
     * so «thier» → «their» and «превет» stays a one-edit correction.
     * Returns -1 if over the cap.
     */
    static int editDistance(String a, String b, int maxDist) {
        int n = a.length();
        int m = b.length();
        if (Math.abs(n - m) > maxDist) return -1;
        int[] prev2 = new int[m + 1];
        int[] prev = new int[m + 1];
        int[] cur = new int[m + 1];
        for (int j = 0; j <= m; j++) prev[j] = j;
        for (int i = 1; i <= n; i++) {
            cur[0] = i;
            int rowMin = cur[0];
            char ca = a.charAt(i - 1);
            for (int j = 1; j <= m; j++) {
                int cost = ca == b.charAt(j - 1) ? 0 : 1;
                int best = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
                if (i > 1 && j > 1
                        && ca == b.charAt(j - 2)
                        && a.charAt(i - 2) == b.charAt(j - 1)) {
                    best = Math.min(best, prev2[j - 2] + 1);
                }
                cur[j] = best;
                if (best < rowMin) rowMin = best;
            }
            if (rowMin > maxDist) return -1;
            int[] tmp = prev2;
            prev2 = prev;
            prev = cur;
            cur = tmp;
        }
        return prev[m] <= maxDist ? prev[m] : -1;
    }

    private static final class Scored {
        final String word;
        final float score;
        final int kind;
        Scored(String word, float score, int kind) {
            this.word = word;
            this.score = score;
            this.kind = kind;
        }
    }
}

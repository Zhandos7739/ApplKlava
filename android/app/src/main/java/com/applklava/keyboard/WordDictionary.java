package com.applklava.keyboard;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Lexicon for suggestions + next-letter boosts.
 * Suggestions see the full sentence before cursor and can replace the current word.
 */
public final class WordDictionary {

    private static final String[] RU = {
            // everyday
            "привет", "пока", "да", "нет", "ок", "хорошо", "спасибо", "пожалуйста",
            "сегодня", "завтра", "вчера", "сейчас", "потом", "можно", "нужно", "хочу",
            "люблю", "знаю", "думаю", "смотрю", "пиши", "напиши", "звони", "позвоню",
            "встреча", "дома", "работа", "учёба", "школа", "универ", "мама", "папа",
            "друг", "подруга", "брат", "сестра", "время", "день", "ночь", "утро",
            "вечером", "утром", "ладно", "конечно", "понял", "поняла",
            "завтрак", "обед", "ужин", "кофе", "чай", "вода", "еда", "деньги",
            "я", "ты", "он", "она", "мы", "вы", "они", "мне", "тебе", "ему", "ей",
            "нас", "вас", "их", "мой", "твой", "наш", "ваш", "его", "её",
            "это", "тот", "эта", "эти", "здесь", "там", "куда", "откуда", "когда",
            "почему", "зачем", "как", "что", "кто", "где", "сколько", "какой", "какая",
            "будет", "было", "была", "были", "есть", "нет", "буду", "будешь", "будем",
            "иду", "идёшь", "идём", "поеду", "приеду", "уехал", "уехала", "приехал",
            "приехала", "скоро", "уже", "ещё", "тоже", "только", "очень", "мало", "много",
            "всё", "все", "всегда", "никогда", "иногда", "часто", "редко", "лучше", "хуже",
            "давай", "давайте", "ладно", "окэй", "окей", "ясно", "понятно", "согласен",
            "согласна", "отлично", "супер", "класс", "круто", "плохо", "нормально",
            "работаю", "учусь", "сплю", "ем", "пью", "читаю", "пишу", "смотрю", "слушаю",
            "встречаемся", "встретимся", "позвонить", "написать", "скинуть", "прислать",
            "магазин", "улица", "город", "метро", "автобус", "такси", "машина", "дом",
            "квартира", "комната", "офис", "занят", "занята", "свободен", "свободна",
            "минута", "час", "неделя", "месяц", "год", "понедельник", "вторник", "среда",
            "четверг", "пятница", "суббота", "воскресенье", "утро", "день", "вечер",
            "дождь", "снег", "солнце", "тепло", "холодно", "жарко", "погода",
            "кино", "сериал", "игра", "музыка", "фото", "видео", "сообщение", "звонок",
            "пожалуйста", "извини", "извините", "прости", "спасибо", "пожалуйста",
            "доброе", "утро", "добрый", "день", "добрый", "вечер", "спокойной", "ночи",
            "как", "дела", "что", "нового", "где", "ты", "я", "тут", "я", "дома",
            "скоро", "буду", "уже", "еду", "на", "связи", "ок", "всё", "хорошо",
            "давай", "завтра", "увидимся", "созвонимся", "напиши", "мне", "позже",
            "не", "могу", "сейчас", "занят", "перезвоню", "через", "минуту", "часа",
            "купи", "принеси", "возьми", "отдай", "подожди", "подожди", "секунду",
            "цена", "рубль", "доллар", "скидка", "заказ", "доставка", "оплата",
            "любовь", "сердце", "счастье", "радость", "печаль", "усталость", "отдых",
            "семья", "дети", "ребёнок", "сын", "дочь", "муж", "жена", "коллега",
            "начальник", "учитель", "врач", "друг", "подруга", "сосед", "соседка",
            // slang / internet
            "норм", "нормас", "чет", "чё", "че", "чёта", "щас", "ща", "хз", "хзн",
            "имхо", "лол", "кек", "рофл", "кринж", "кринжово", "имба", "имбово",
            "го", "гоу", "пж", "плз", "плиз", "спс", "пасиб", "пасиба", "благодарю",
            "бро", "братан", "тип", "типо", "типа", "короч", "короче", "ваще", "вообще",
            "вобщем", "ток", "ниче", "ничё", "ничего", "пон",
            "ахах", "ахаха", "бля", "блин", "жесть", "жестко", "кайф", "кайфово",
            "топ", "топово", "огонь", "база", "базировано", "скилл", "скилловый",
            "флекс", "чилл", "чилловый", "вайб", "вайбово", "атмосфера", "душный",
            "душнила", "токсик", "хейт", "хейтер", "лайк", "репост", "сторис", "рилс",
            "мем", "мемы", "мемный", "странный", "треш", "трешово", "рофлишь", "троллишь",
            "агриться", "агришься", "бан", "забанили", "разбан", "онлайн", "оффлайн",
            "вк", "тг", "телега", "вотсап", "инста", "тикток", "ютуб", "вайбер",
            "скуф", "скуфиня", "сигма", "олд", "ньюфаг", "рофлано", "рилли",
            "дедлайн", "деадлайн", "репит", "репитну", "апнуть", "апнул", "даунгрейд",
            "кринжанул", "рофланул", "залил", "слил", "флексил", "чиллим",
            "окс", "реально", "серьёзно", "серьозно", "прикол", "прикольно", "смешно", "угар",
            "угарал", "жиза", "жизненно", "респект", "красава", "молодец", "тащусь",
            "офигеть", "офигел", "капец", "пипец", "жесткач",
            "тема", "темка", "движ", "движуха", "туса", "тусовка", "тусим", "тусанем",
            "хайп", "хайповый", "чекни", "скинь", "кинь", "перешли",
            "доставка", "самовывоз", "кэш", "безнал", "крипта", "токен", "нфт"
    };

    private static final String[] EN = {
            "hello", "hi", "hey", "bye", "yes", "no", "ok", "okay", "thanks", "please",
            "today", "tomorrow", "yesterday", "now", "later", "love", "know", "think",
            "home", "work", "school", "friend", "time", "day", "night", "morning",
            "i", "you", "he", "she", "we", "they", "me", "him", "her", "us", "them",
            "my", "your", "his", "our", "their", "this", "that", "these", "those",
            "here", "there", "where", "when", "why", "how", "what", "who", "which",
            "will", "was", "were", "been", "have", "has", "had", "do", "does", "did",
            "can", "could", "would", "should", "may", "might", "must", "need", "want",
            "go", "going", "went", "come", "coming", "came", "see", "saw", "look",
            "make", "made", "get", "got", "take", "took", "give", "gave", "tell",
            "say", "said", "call", "text", "message", "meet", "meeting", "soon",
            "already", "still", "also", "only", "very", "much", "many", "little",
            "good", "bad", "great", "fine", "nice", "cool", "sorry", "thanks",
            "morning", "evening", "night", "week", "month", "year", "hour", "minute",
            "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday",
            "food", "water", "coffee", "tea", "money", "price", "order", "delivery",
            "busy", "free", "tired", "happy", "sad", "family", "kids", "child",
            "city", "street", "house", "apartment", "office", "shop", "car", "bus",
            "rain", "snow", "sun", "hot", "cold", "weather", "movie", "music", "photo",
            "right", "left", "up", "down", "before", "after", "because", "about",
            "really", "actually", "probably", "maybe", "sure", "definitely", "alright",
            // slang
            "lol", "lmao", "rofl", "brb", "idk", "idc", "tbh", "imo", "imho", "rn",
            "fr", "ngl", "lowkey", "highkey", "sus", "vibe", "vibes", "cap", "nocap",
            "bet", "goat", "mid", "fire", "slay", "based", "cringe", "flex", "chill",
            "stan", "simp", "ghosted", "dm", "irl", "afk", "gg", "wp", "ez", "op",
            "skill", "buff", "nerf", "meta", "hype", "fomo", "yolo", "asap", "btw",
            "omg", "wtf", "smh", "ikr", "af", "tho", "gonna", "wanna", "gotta",
            "kinda", "sorta", "lit", "salty", "toxic", "ratio", "cope", "seethe",
            "noob", "pro", "clutch", "carry", "throw", "boost"
    };

    /** Simple previous-word → likely next-word hints (sentence context). */
    private static final String[][] RU_BIGRAMS = {
            {"как", "дела"}, {"как", "ты"}, {"что", "делаешь"}, {"где", "ты"},
            {"я", "дома"}, {"я", "занят"}, {"я", "занята"}, {"скоро", "буду"},
            {"уже", "еду"}, {"на", "связи"}, {"всё", "хорошо"}, {"доброе", "утро"},
            {"добрый", "день"}, {"добрый", "вечер"}, {"спокойной", "ночи"},
            {"давай", "завтра"}, {"напиши", "мне"}, {"позвоню", "позже"},
            {"не", "могу"}, {"через", "минуту"}, {"очень", "хорошо"},
            {"очень", "плохо"}, {"мне", "нужно"}, {"я", "хочу"}, {"я", "люблю"},
            {"что", "нового"}, {"всё", "норм"}, {"чё", "как"}, {"го", "гулять"},
            {"го", "кино"}, {"го", "кушать"}, {"на", "работе"}, {"после", "работы"},
            {"до", "встречи"}, {"без", "проблем"}, {"всё", "понял"}, {"всё", "поняла"}
    };

    private static final String[][] EN_BIGRAMS = {
            {"how", "are"}, {"are", "you"}, {"what", "up"}, {"where", "are"},
            {"i", "am"}, {"i", "m"}, {"see", "you"}, {"talk", "later"},
            {"good", "morning"}, {"good", "night"}, {"thank", "you"},
            {"let", "me"}, {"i", "need"}, {"i", "want"}, {"i", "love"},
            {"on", "my"}, {"at", "home"}, {"at", "work"}, {"right", "now"},
            {"see", "ya"}, {"call", "me"}, {"text", "me"}, {"be", "there"}
    };

    private final Map<Character, Float> nextBoostRu = new HashMap<>();
    private final Map<Character, Float> nextBoostEn = new HashMap<>();
    private final Map<String, List<String>> nextRu = new HashMap<>();
    private final Map<String, List<String>> nextEn = new HashMap<>();
    private final String[] ruWords;
    private final String[] enWords;

    public WordDictionary() {
        ruWords = unique(RU);
        enWords = unique(EN);
        warm();
        indexBigrams(RU_BIGRAMS, nextRu);
        indexBigrams(EN_BIGRAMS, nextEn);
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

    private static void indexBigrams(String[][] pairs, Map<String, List<String>> into) {
        for (String[] p : pairs) {
            if (p.length < 2) continue;
            String a = p[0].toLowerCase(Locale.ROOT);
            String b = p[1].toLowerCase(Locale.ROOT);
            List<String> list = into.get(a);
            if (list == null) {
                list = new ArrayList<>();
                into.put(a, list);
            }
            if (!list.contains(b)) list.add(b);
        }
    }

    private void warm() {
        for (String w : ruWords) {
            String s = w.replace(" ", "");
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (Character.isLetter(c)) {
                    nextBoostRu.put(c, nextBoostRu.getOrDefault(c, 0f) + 0.01f);
                }
            }
        }
        for (String w : enWords) {
            String s = w.replace(" ", "");
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (Character.isLetter(c)) {
                    nextBoostEn.put(c, nextBoostEn.getOrDefault(c, 0f) + 0.01f);
                }
            }
        }
    }

    public float letterBoost(char ch, boolean english) {
        Map<Character, Float> m = english ? nextBoostEn : nextBoostRu;
        return m.getOrDefault(Character.toLowerCase(ch), 0f);
    }

    /** Next-letter boost given current prefix (stronger than global). */
    public float nextLetterBoost(String prefix, char candidate, boolean english) {
        if (prefix == null) prefix = "";
        prefix = prefix.toLowerCase(Locale.ROOT);
        String[] words = english ? enWords : ruWords;
        float score = 0f;
        char want = Character.toLowerCase(candidate);
        for (String w : words) {
            String s = w.toLowerCase(Locale.ROOT);
            if (s.startsWith(prefix) && s.length() > prefix.length()) {
                if (s.charAt(prefix.length()) == want) {
                    float wgt = 1f / (1f + (s.length() - prefix.length()));
                    if (s.length() <= 6) wgt *= 1.25f;
                    score += wgt;
                }
            }
        }
        return score;
    }

    /**
     * Suggestions using full sentence before cursor.
     * Replaces / completes the current (last) word; boosts words that fit after the previous word.
     */
    public List<String> suggestions(String prefix, String sentenceBefore, boolean english, int limit) {
        List<String> out = new ArrayList<>();
        if (limit <= 0) return out;

        String prev = previousWord(sentenceBefore);
        String cur = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);

        if (cur.isEmpty()) {
            // Prefer next-word from sentence context, then seed chips.
            Map<String, List<String>> bigrams = english ? nextEn : nextRu;
            List<String> next = bigrams.get(prev);
            if (next != null) {
                for (String w : next) {
                    if (out.size() >= limit) break;
                    if (!out.contains(w)) out.add(w);
                }
            }
            String[] seed = english
                    ? new String[]{"ok", "thanks", "later", "lol", "idk", "tbh"}
                    : new String[]{"ок", "спасибо", "норм", "щас", "хз", "го"};
            for (String s : seed) {
                if (out.size() >= limit) break;
                if (!out.contains(s)) out.add(s);
            }
            return out;
        }

        String[] words = english ? enWords : ruWords;
        Map<String, List<String>> bigrams = english ? nextEn : nextRu;
        List<String> contextNext = bigrams.get(prev);

        List<Scored> scored = new ArrayList<>();
        for (String w : words) {
            String s = w.toLowerCase(Locale.ROOT);
            if (s.equals(cur)) continue;
            float score = scoreCandidate(cur, s, contextNext);
            if (score > 0f) scored.add(new Scored(w, score));
        }
        scored.sort((a, b) -> Float.compare(b.score, a.score));
        for (Scored sc : scored) {
            if (out.size() >= limit) break;
            out.add(sc.word);
        }
        return out;
    }

    private float scoreCandidate(String typed, String candidate, List<String> contextNext) {
        float score = 0f;
        if (candidate.startsWith(typed)) {
            score = 10f + 2f / (1f + candidate.length() - typed.length());
        } else if (typed.length() >= 2) {
            int dist = editDistance(typed, candidate, 2);
            if (dist < 0) return 0f;
            // Fuzzy: mistyped word in sentence → offer replacement.
            if (dist == 1) score = 6.5f;
            else if (dist == 2 && typed.length() >= 4) score = 4.0f;
            else return 0f;
            // Prefer similar length.
            score -= Math.abs(candidate.length() - typed.length()) * 0.35f;
        } else {
            return 0f;
        }
        if (contextNext != null && contextNext.contains(candidate)) {
            score += 3.5f;
        }
        if (candidate.length() <= 6) score += 0.2f;
        return score;
    }

    /** Last completed word before the current (possibly partial) token. */
    public static String previousWord(String sentenceBefore) {
        if (sentenceBefore == null || sentenceBefore.isEmpty()) return "";
        String s = sentenceBefore;
        int end = s.length() - 1;
        // skip trailing partial word letters
        while (end >= 0 && isWordChar(s.charAt(end))) end--;
        // skip spaces / punct between words
        while (end >= 0 && !isWordChar(s.charAt(end))) end--;
        if (end < 0) return "";
        int start = end;
        while (start >= 0 && isWordChar(s.charAt(start))) start--;
        return s.substring(start + 1, end + 1).toLowerCase(Locale.ROOT);
    }

    private static boolean isWordChar(char c) {
        return Character.isLetter(c) || c == '\'' || c == '-' || c == 'ё' || c == 'Ё';
    }

    /** Levenshtein capped at maxDist; returns -1 if over. */
    private static int editDistance(String a, String b, int maxDist) {
        int n = a.length();
        int m = b.length();
        if (Math.abs(n - m) > maxDist) return -1;
        int[] prev = new int[m + 1];
        int[] cur = new int[m + 1];
        for (int j = 0; j <= m; j++) prev[j] = j;
        for (int i = 1; i <= n; i++) {
            cur[0] = i;
            int rowMin = cur[0];
            char ca = a.charAt(i - 1);
            for (int j = 1; j <= m; j++) {
                int cost = ca == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
                if (cur[j] < rowMin) rowMin = cur[j];
            }
            if (rowMin > maxDist) return -1;
            int[] tmp = prev;
            prev = cur;
            cur = tmp;
        }
        return prev[m] <= maxDist ? prev[m] : -1;
    }

    private static final class Scored {
        final String word;
        final float score;
        Scored(String word, float score) {
            this.word = word;
            this.score = score;
        }
    }
}

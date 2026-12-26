package com.applklava.keyboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Compact soft keyboard: Nano dynamic zones, space-swipe language switch (RU/EN),
 * sentence-aware dictionary suggestions. No zone-ring overlays.
 * Hold «Обыч.» to freeze zone radius (does not switch system IME).
 */
public class KlavaKeyboardView extends View {

    public interface Listener {
        void onKey(String label);
        void onSwitchToSystem();
        void onOpenSettings();
        /** Current composing word prefix before cursor (letters only). */
        String currentWordPrefix();
        /** Full sentence (or recent text) before cursor for context-aware replace. */
        String sentenceBeforeCursor();
        /** Replace current word with suggestion (sees full sentence context). */
        void replaceCurrentWord(String word);
        /** Quiet swap of the current token, then the normal corrected text. */
        void replaceCurrentWordAnimated(String word);
        /** Wipe all text in the focused field. */
        void onDeleteAll();
    }

    private static final String[][] LAYOUT_RU = {
            {"й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х"},
            {"ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э"},
            {"⇧", "я", "ч", "с", "м", "и", "т", "ь", "б", "ю", "⌫"},
            {"123", ",", "😊", "␣", ".", "↵"}
    };

    private static final String[][] LAYOUT_EN = {
            {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
            {"a", "s", "d", "f", "g", "h", "j", "k", "l"},
            {"⇧", "z", "x", "c", "v", "b", "n", "m", "⌫"},
            {"123", ",", "😊", "␣", ".", "↵"}
    };

    private static final String[][] LAYOUT_NUM = {
            // Numbers + common symbols on ONE screen (not digits-only)
            {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
            {"-", "—", "/", ":", ";", "(", ")", "$", "&", "@", "\""},
            {"#+=", ".", ",", "?", "!", "'", "#", "%", "*", "⌫"},
            {"ABC", "😊", "␣", "=", "↵"}
    };

    private static final String[][] LAYOUT_SYM = {
            {"[", "]", "{", "}", "<", ">", "^", "~", "`", "\\"},
            {"€", "£", "¥", "₽", "•", "—", "_", "|", "№", "§"},
            {"123", "©", "®", "™", "✓", "π", "÷", "×", "⌫"},
            {"ABC", "😊", "␣", ".", "↵"}
    };

    private static final String[][] LAYOUT_EMOJI = {
            {"😀", "😃", "😄", "😁", "😆", "😅", "😂", "🤣"},
            {"😊", "😇", "🙂", "😉", "😍", "🥰", "😘", "😋"},
            {"😜", "😎", "🤩", "🥳", "😏", "😢", "😭", "😡"},
            {"👍", "👎", "👏", "🙏", "💪", "❤", "🔥", "✨"},
            {"ABC", "🎉", "␣", "💯", "⌫"}
    };

    /** 0 = letters, 1 = numbers, 2 = more symbols, 3 = emoji */
    private int page;

    private static final Map<String, Float> FREQ_RU = new HashMap<>();
    private static final Map<String, Float> FREQ_EN = new HashMap<>();
    static {
        FREQ_RU.put("о", 1.00f); FREQ_RU.put("е", 0.92f); FREQ_RU.put("а", 0.90f); FREQ_RU.put("и", 0.82f);
        FREQ_RU.put("н", 0.78f); FREQ_RU.put("т", 0.72f); FREQ_RU.put("с", 0.68f); FREQ_RU.put("р", 0.62f);
        FREQ_RU.put("в", 0.58f); FREQ_RU.put("л", 0.55f); FREQ_RU.put("к", 0.50f); FREQ_RU.put("м", 0.46f);
        FREQ_RU.put("д", 0.44f); FREQ_RU.put("п", 0.42f); FREQ_RU.put("у", 0.40f); FREQ_RU.put("я", 0.36f);
        FREQ_RU.put("ы", 0.34f); FREQ_RU.put("ь", 0.32f); FREQ_RU.put("г", 0.30f); FREQ_RU.put("з", 0.28f);
        FREQ_RU.put("б", 0.26f); FREQ_RU.put("ч", 0.24f); FREQ_RU.put("й", 0.20f); FREQ_RU.put("х", 0.18f);
        FREQ_RU.put("ж", 0.16f); FREQ_RU.put("ш", 0.15f); FREQ_RU.put("ю", 0.14f); FREQ_RU.put("ц", 0.12f);
        FREQ_RU.put("щ", 0.10f); FREQ_RU.put("э", 0.08f); FREQ_RU.put("ф", 0.06f);

        FREQ_EN.put("e", 1.00f); FREQ_EN.put("t", 0.91f); FREQ_EN.put("a", 0.82f); FREQ_EN.put("o", 0.75f);
        FREQ_EN.put("i", 0.70f); FREQ_EN.put("n", 0.67f); FREQ_EN.put("s", 0.63f); FREQ_EN.put("h", 0.60f);
        FREQ_EN.put("r", 0.55f); FREQ_EN.put("d", 0.43f); FREQ_EN.put("l", 0.40f); FREQ_EN.put("c", 0.28f);
        FREQ_EN.put("u", 0.27f); FREQ_EN.put("m", 0.24f); FREQ_EN.put("w", 0.23f); FREQ_EN.put("f", 0.22f);
        FREQ_EN.put("g", 0.20f); FREQ_EN.put("y", 0.19f); FREQ_EN.put("p", 0.18f); FREQ_EN.put("b", 0.15f);
        FREQ_EN.put("v", 0.10f); FREQ_EN.put("k", 0.08f); FREQ_EN.put("j", 0.02f); FREQ_EN.put("x", 0.02f);
        FREQ_EN.put("q", 0.01f); FREQ_EN.put("z", 0.01f);
    }

    private final List<Key> keys = new ArrayList<>();
    private final List<RectF> suggestHit = new ArrayList<>();
    private final List<String> suggestWords = new ArrayList<>();
    private final List<Integer> suggestKinds = new ArrayList<>();
    private WordDictionary dict;
    private final ExecutorService suggestExecutor = Executors.newSingleThreadExecutor(daemonFactory("klava-suggest"));
    private final AtomicInteger suggestGeneration = new AtomicInteger();
    /** Prefix / sentence / language the current strip was computed for. */
    private String suggestForPrefix = "";
    private String suggestForSentence = "";
    private boolean suggestForEnglish;
    private final RectF systemBtn = new RectF();
    private boolean systemBtnPressed;
    /** SwiftKey-style chevron on the right edge of the suggestion row. */
    private final RectF expandBtn = new RectF();
    private boolean expandPressed;
    private boolean aiPanelOpen;
    private float panelH;
    private final RectF aiCard = new RectF();
    private boolean aiCardPressed;
    private String replaceFrom;
    private String replaceTo;
    private long replaceStart;
    private static final long REPLACE_MS = 190L;

    private final Paint keyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint keyPressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint specialKeyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint enterKeyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint spaceKeyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shiftOnPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint specialPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chipTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint typedTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint correctTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint langToastPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Listener listener;
    private SharedPreferences prefs;

    private boolean english;
    private boolean shift;
    private boolean caps;
    private Key pressedKey;
    private Key chosenKey;
    private long flashUntil;

    private float biasX, biasY;
    private float lastX, lastY;
    private long lastT;
    private boolean hasLast;

    private float zoneWidth = 1.45f;
    private float freqWeight = 0.55f;
    private float speedForgive = 0.70f;
    private float calibRate = 0.12f;
    private boolean hapticOn = true;
    private boolean lightTheme;
    private int specialTextColor = 0xFFE5E5EA;

    private boolean altTracking;
    private boolean altFired;
    private Key altKey;
    private String[] altChoices;
    private int altIndex;
    private float altDownX;

    private int activePointerId = MotionEvent.INVALID_POINTER_ID;
    private float downX, downY;
    private boolean spaceTracking;
    private boolean spaceSwiped;
    private float spaceDragDx;
    private long spaceDownAt;
    private String langToast;
    private long langToastUntil;

    /** SwiftKey-style layout swap: short slide + fade after a spacebar swipe. */
    private final List<Key> outgoingKeys = new ArrayList<>();
    private boolean layoutAnimating;
    private float layoutAnimT;
    private float layoutAnimDir;
    private long layoutAnimStart;
    private long langStripUntil;

    private float suggestH;
    private float keyboardH;
    private int navInsetPx;

    /** «Фикс.» keeps the zone radius constant. Letter and word correction stay on. */
    private boolean zoneFrozen;
    /** Letter already inserted on press, so a fast next finger does not lose the key. */
    private boolean committedOnDown;
    private long pressDownAt;
    private float pressTravel;
    private float lastTouchX, lastTouchY;
    private boolean normalBtnTracking;
    private boolean normalBtnDidHold;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean backspaceTracking;
    private boolean backspaceDidFull;
    private final Runnable backspaceLongPress = new Runnable() {
        @Override public void run() {
            if (!backspaceTracking) return;
            backspaceDidFull = true;
            if (listener != null) listener.onDeleteAll();
            // keep pressed look briefly, then clear
            scheduleFlashClear(1800);
            refreshSuggestions();
            invalidate();
        }
    };
    private final Runnable normalHold = new Runnable() {
        @Override public void run() {
            if (!normalBtnTracking) return;
            normalBtnDidHold = true;
            // Toggle sticky freeze: hold again (or tap) to clear.
            zoneFrozen = !zoneFrozen;
            langToast = zoneFrozen ? "Зона фикс." : "Зона динамо";
            langToastUntil = SystemClock.uptimeMillis() + 800;
            scheduleFlashClear(800);
            invalidate();
        }
    };
    private final Runnable flashClear = new Runnable() {
        @Override public void run() {
            chosenKey = null;
            pressedKey = null;
            langToast = null;
            invalidate();
        }
    };
    private final Runnable layoutAnimTick = new Runnable() {
        @Override public void run() {
            if (!layoutAnimating) return;
            float t = (SystemClock.uptimeMillis() - layoutAnimStart) / 180f;
            if (t >= 1f) {
                layoutAnimating = false;
                layoutAnimT = 1f;
                outgoingKeys.clear();
                invalidate();
                return;
            }
            layoutAnimT = t;
            invalidate();
            handler.postDelayed(this, 16);
        }
    };
    private final Runnable langStripClear = new Runnable() {
        @Override public void run() {
            langStripUntil = 0;
            invalidate();
        }
    };
    private final Runnable altLongPress = new Runnable() {
        @Override public void run() {
            if (!altTracking || altKey == null) return;
            String base = LongPressMap.displayBase(altKey.label, shift || caps);
            altChoices = LongPressMap.alternates(altKey.label, shift || caps);
            if (altChoices.length == 0) {
                altChoices = LongPressMap.alternates(base, false);
            }
            if (altChoices.length == 0) return;
            // The letter was inserted on press. Take it back before the alternate popup.
            if (committedOnDown && listener != null) {
                listener.onKey("⌫");
                committedOnDown = false;
            }
            altFired = true;
            altIndex = 0;
            hapticTap();
            invalidate();
        }
    };

    public KlavaKeyboardView(Context context) {
        super(context);
        init(context);
    }

    public KlavaKeyboardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public KlavaKeyboardView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        prefs = context.getSharedPreferences("applklava", Context.MODE_PRIVATE);
        dict = new WordDictionary(context, () -> handler.post(() -> {
            refreshSuggestions();
            invalidate();
        }));
        loadPrefs();

        Typeface sans = Typeface.create("sans-serif", Typeface.NORMAL);
        Typeface sansMed = Typeface.create("sans-serif-medium", Typeface.NORMAL);

        dividerPaint.setStrokeWidth(dp(1));

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(sans);
        specialPaint.setTextAlign(Paint.Align.CENTER);
        specialPaint.setTypeface(sansMed);
        hintPaint.setTextAlign(Paint.Align.CENTER);
        hintPaint.setTypeface(sans);
        chipTextPaint.setTextAlign(Paint.Align.CENTER);
        chipTextPaint.setTypeface(sans);
        typedTextPaint.setTextAlign(Paint.Align.CENTER);
        typedTextPaint.setTypeface(sans);
        typedTextPaint.setUnderlineText(true);
        correctTextPaint.setTextAlign(Paint.Align.CENTER);
        correctTextPaint.setTypeface(sansMed);
        langToastPaint.setTextAlign(Paint.Align.CENTER);
        langToastPaint.setTypeface(sansMed);
        langToastPaint.setTextSize(dp(15));
        applyTheme();

        setClickable(true);
        setFocusable(false);
        setHapticFeedbackEnabled(true);

        ViewCompat.setOnApplyWindowInsetsListener(this, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.navigationBars());
            int bottom = Math.max(bars.bottom, fallbackNavInset());
            if (navInsetPx != bottom) {
                navInsetPx = bottom;
                requestLayout();
            }
            return insets;
        });
    }

    private int fallbackNavInset() {
        int resId = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        int sys = resId > 0 ? getResources().getDimensionPixelSize(resId) : 0;
        // Extra cushion so space isn't under Home / gesture bar.
        return Math.max(sys, (int) dp(28));
    }

    private int navPad() {
        return navInsetPx > 0 ? navInsetPx : fallbackNavInset();
    }

    private void scheduleFlashClear(long delayMs) {
        handler.removeCallbacks(flashClear);
        flashUntil = SystemClock.uptimeMillis() + delayMs;
        handler.postDelayed(flashClear, delayMs);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void reloadPrefs() {
        loadPrefs();
        refreshSuggestions();
        invalidate();
    }

    private void loadPrefs() {
        zoneWidth = prefs.getFloat("zoneWidth", 1.45f);
        freqWeight = prefs.getFloat("freqWeight", 0.55f);
        speedForgive = prefs.getFloat("speedForgive", 0.70f);
        calibRate = prefs.getFloat("calibRate", 0.12f);
        biasX = prefs.getFloat("biasX", 0f);
        biasY = prefs.getFloat("biasY", 0f);
        english = prefs.getBoolean("english", false);
        hapticOn = prefs.getBoolean("haptic", true);
        lightTheme = prefs.getBoolean("lightTheme", false);
        dict.setUserWords(UserLexicon.parse(prefs.getString("userWords", "")));
        applyTheme();
    }

    private void applyTheme() {
        if (lightTheme) {
            bgPaint.setColor(0xFFD1D5DB);
            barPaint.setColor(0xFFD1D5DB);
            keyPaint.setColor(0xFFFFFFFF);
            keyPressPaint.setColor(0xFFC7C7CC);
            specialKeyPaint.setColor(0xFFAEB4BE);
            enterKeyPaint.setColor(0xFF5B7C99);
            spaceKeyPaint.setColor(0xFFFFFFFF);
            shiftOnPaint.setColor(0xFF8E8E93);
            dividerPaint.setColor(0xFFB0B4BB);
            textPaint.setColor(0xFF1C1C1E);
            specialPaint.setColor(0xFF1C1C1E);
            specialTextColor = 0xFF1C1C1E;
            hintPaint.setColor(0xFF636366);
            chipPaint.setColor(0xFFE5E7EB);
            chipTextPaint.setColor(0xFF1C1C1E);
            typedTextPaint.setColor(0xFF3A3A3C);
            correctTextPaint.setColor(0xFF111111);
            langToastPaint.setColor(0xFF1C1C1E);
        } else {
            bgPaint.setColor(0xFF1C1C1E);
            barPaint.setColor(0xFF1C1C1E);
            keyPaint.setColor(0xFF3A3A3C);
            keyPressPaint.setColor(0xFF636366);
            specialKeyPaint.setColor(0xFF2C2C2E);
            enterKeyPaint.setColor(0xFF3D4C63);
            spaceKeyPaint.setColor(0xFF3A3A3C);
            shiftOnPaint.setColor(0xFFD0D0D2);
            dividerPaint.setColor(0xFF3A3A3C);
            textPaint.setColor(0xFFF2F2F7);
            specialPaint.setColor(0xFFE5E5EA);
            specialTextColor = 0xFFE5E5EA;
            hintPaint.setColor(0xFFAEAEB2);
            chipPaint.setColor(0xFF2C2C2E);
            chipTextPaint.setColor(0xFFF2F2F7);
            typedTextPaint.setColor(0xFFD1D1D6);
            correctTextPaint.setColor(0xFFFFFFFF);
            langToastPaint.setColor(0xFFF2F2F7);
        }
    }

    private void hapticTap() {
        if (!hapticOn) return;
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }

    private void saveLang() {
        prefs.edit().putBoolean("english", english).apply();
    }

    private void saveBias() {
        prefs.edit().putFloat("biasX", biasX).putFloat("biasY", biasY).apply();
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    /** Center of a laid-out key. Used by typing tests. */
    float[] keyCenterForTest(String label) {
        for (Key k : keys) {
            if (label.equals(k.label)) return new float[]{k.cx, k.cy};
        }
        return null;
    }

    private int screenHeight() {
        WindowManager wm = (WindowManager) getContext().getSystemService(Context.WINDOW_SERVICE);
        DisplayMetrics dm = new DisplayMetrics();
        if (wm != null) {
            wm.getDefaultDisplay().getMetrics(dm);
            return dm.heightPixels;
        }
        return getResources().getDisplayMetrics().heightPixels;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        // Fit small phones: ~30% of screen for keys+suggestions, plus nav pad.
        int target = Math.round(screenHeight() * 0.30f);
        int minH = (int) dp(190);
        int maxH = (int) dp(236);
        int content = Math.max(minH, Math.min(maxH, target));
        suggestH = dp(40);
        panelH = aiPanelOpen ? dp(72) : 0f;
        keyboardH = content - suggestH;
        int h = content + Math.round(panelH) + navPad();
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        suggestH = dp(40);
        panelH = aiPanelOpen ? dp(72) : 0f;
        int nav = navPad();
        keyboardH = Math.max(dp(140), h - suggestH - panelH - nav);
        layoutKeys(w, (int) keyboardH);
        refreshSuggestions();
    }

    private String[][] currentLayout() {
        if (page == 1) return LAYOUT_NUM;
        if (page == 2) return LAYOUT_SYM;
        if (page == 3) return LAYOUT_EMOJI;
        return english ? LAYOUT_EN : LAYOUT_RU;
    }

    private void relayout() {
        if (getWidth() <= 0) return;
        layoutKeys(getWidth(), (int) keyboardH);
        layoutSuggestionHits();
        invalidate();
    }

    private void setPage(int p) {
        page = p;
        shift = false;
        relayout();
        refreshSuggestions();
    }

    private void layoutKeys(int w, int h) {
        keys.clear();
        String[][] layout = currentLayout();
        float pad = dp(5);
        float gap = dp(5);
        float topPad = dp(6);
        float rowH = (h - topPad - pad - gap * (layout.length - 1)) / (float) layout.length;

        for (int r = 0; r < layout.length; r++) {
            String[] row = layout[r];
            float[] weights = new float[row.length];
            float total = 0f;
            for (int i = 0; i < row.length; i++) {
                weights[i] = weightFor(row[i]);
                total += weights[i];
            }
            float inset = 0f;
            // Classic QWERTY: home row is slightly inset.
            if (page == 0 && english && r == 1) {
                inset = dp(14);
            }
            float x = pad + inset;
            float usable = w - (pad + inset) * 2 - gap * (row.length - 1);
            float y = suggestH + panelH + topPad + r * (rowH + gap);
            for (int i = 0; i < row.length; i++) {
                float kw = usable * (weights[i] / total);
                Key k = new Key();
                k.label = row[i];
                k.bounds.set(x, y, x + kw, y + rowH);
                k.cx = k.bounds.centerX();
                k.cy = k.bounds.centerY();
                k.halfW = kw / 2f;
                k.halfH = rowH / 2f;
                keys.add(k);
                x += kw + gap;
            }
        }
    }

    private float weightFor(String label) {
        switch (label) {
            case "␣": return 4.2f;
            case "😊": return 1.15f;
            case "⌫":
            case "↵":
            case "⇧": return 1.45f;
            case "123":
            case "ABC":
            case "#+=": return 1.55f;
            case ",":
            case ".":
            case "<":
            case ">": return 1.0f;
            default: return 1f;
        }
    }

    private static ThreadFactory daemonFactory(final String name) {
        return new ThreadFactory() {
            @Override public Thread newThread(Runnable r) {
                Thread t = new Thread(r, name);
                t.setDaemon(true);
                return t;
            }
        };
    }

    public void refreshSuggestions() {
        final String prefix = listener != null ? safe(listener.currentWordPrefix()) : "";
        final String sentence = listener != null ? safe(listener.sentenceBeforeCursor()) : "";
        final boolean en = english;
        final int limit = page == 0 ? 3 : 0;
        final int gen = suggestGeneration.incrementAndGet();
        final WordDictionary ready = dict;
        // Never wait for dictionary load or suggestion search on the UI thread.
        // Keep the previous strip until a matching result arrives.
        if (limit <= 0 || ready == null) {
            if (limit <= 0) {
                suggestWords.clear();
                suggestKinds.clear();
                suggestForPrefix = prefix;
                suggestForSentence = sentence;
                suggestForEnglish = en;
            }
            layoutSuggestionHits();
            invalidate();
            return;
        }
        try {
            suggestExecutor.execute(new Runnable() {
                @Override public void run() {
                    if (gen != suggestGeneration.get()) return;
                    final List<WordDictionary.Suggestion> found;
                    try {
                        found = ready.suggestDetailed(prefix, sentence, en, limit);
                    } catch (Throwable t) {
                        WordDictionary.logError("Suggestion search failed", t);
                        return;
                    }
                    if (gen != suggestGeneration.get()) return;
                    handler.post(new Runnable() {
                        @Override public void run() {
                            applySuggestions(gen, prefix, sentence, en, found);
                        }
                    });
                }
            });
        } catch (RejectedExecutionException ignored) {
        }
        layoutSuggestionHits();
        invalidate();
    }

    private void applySuggestions(int gen, String prefix, String sentence, boolean en,
                                  List<WordDictionary.Suggestion> found) {
        if (gen != suggestGeneration.get()) return;
        if (en != english || page != 0) return;
        String nowPrefix = listener != null ? safe(listener.currentWordPrefix()) : "";
        String nowSentence = listener != null ? safe(listener.sentenceBeforeCursor()) : "";
        if (!prefix.equals(nowPrefix) || !sentence.equals(nowSentence)) return;
        suggestWords.clear();
        suggestKinds.clear();
        if (found != null) {
            for (WordDictionary.Suggestion s : found) {
                if (s == null || s.word == null) continue;
                suggestWords.add(s.word);
                suggestKinds.add(s.kind);
            }
        }
        suggestForPrefix = prefix;
        suggestForSentence = sentence;
        suggestForEnglish = en;
        layoutSuggestionHits();
        invalidate();
    }

    private boolean suggestionsMatchCurrent() {
        if (suggestForEnglish != english) return false;
        String prefix = listener != null ? safe(listener.currentWordPrefix()) : "";
        String sentence = listener != null ? safe(listener.sentenceBeforeCursor()) : "";
        return prefix.equals(suggestForPrefix) && sentence.equals(suggestForSentence);
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    private void layoutSuggestionHits() {
        suggestHit.clear();
        if (getWidth() <= 0) return;
        float pad = dp(6);
        float top = dp(5);
        float h = suggestH - dp(10);
        float sysW = dp(58);
        systemBtn.set(pad, top, pad + sysW, top + h);

        float chevW = dp(36);
        expandBtn.set(getWidth() - pad - chevW, top, getWidth() - pad, top + h);

        float left = systemBtn.right + dp(4);
        if (suggestWords.isEmpty()) return;
        float usable = expandBtn.left - dp(2) - left;
        float chipW = usable / suggestWords.size();
        for (int i = 0; i < suggestWords.size(); i++) {
            float x = left + i * chipW;
            suggestHit.add(new RectF(x, top, x + chipW, top + h));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawRect(0, 0, getWidth(), getHeight(), bgPaint);
        long now = SystemClock.uptimeMillis();
        canvas.save();
        canvas.clipRect(0, suggestH + panelH, getWidth(), getHeight());
        if (layoutAnimating && !outgoingKeys.isEmpty()) {
            float fadeOut = 1f - layoutAnimT;
            float slide = dp(18) * layoutAnimT * layoutAnimDir;
            drawKeyList(canvas, outgoingKeys, fadeOut, -slide, now, true);
            drawKeyList(canvas, keys, layoutAnimT, slide * 0.35f, now, false);
        } else {
            drawKeyList(canvas, keys, 1f, 0f, now, false);
        }
        canvas.restore();
        canvas.drawRect(0, 0, getWidth(), suggestH, barPaint);
        canvas.drawLine(0, suggestH, getWidth(), suggestH, dividerPaint);
        if (aiPanelOpen && panelH > 0f) {
            drawAiPanel(canvas);
        }
        if ((spaceTracking && Math.abs(spaceDragDx) > dp(6)) || now < langStripUntil) {
            drawLanguageStrip(canvas, now);
        }
        if (altFired && altChoices != null && altChoices.length > 0 && altKey != null) {
            drawAltPopup(canvas);
        }

        boolean sysPress = systemBtnPressed || zoneFrozen;
        canvas.drawRoundRect(systemBtn, dp(8), dp(8), sysPress ? keyPressPaint : chipPaint);
        chipTextPaint.setTextSize(dp(12));
        float sysTy = systemBtn.centerY() - (chipTextPaint.descent() + chipTextPaint.ascent()) / 2f;
        canvas.drawText(zoneFrozen ? "Фикс." : "Обыч.", systemBtn.centerX(), sysTy, chipTextPaint);

        for (int i = 0; i < suggestWords.size() && i < suggestHit.size(); i++) {
            RectF r = suggestHit.get(i);
            if (i > 0) {
                canvas.drawLine(r.left, r.top + dp(6), r.left, r.bottom - dp(6), dividerPaint);
            }
            int kind = i < suggestKinds.size() ? suggestKinds.get(i) : WordDictionary.KIND_COMPLETE;
            Paint tp = chipTextPaint;
            if (kind == WordDictionary.KIND_TYPED) tp = typedTextPaint;
            else if (kind == WordDictionary.KIND_CORRECT) tp = correctTextPaint;
            tp.setTextSize(dp(14));
            float ty = r.centerY() - (tp.descent() + tp.ascent()) / 2f;
            if (replaceTo != null && replaceTo.equals(suggestWords.get(i)) && replaceFrom != null) {
                drawReplaceSwap(canvas, r, tp, ty);
            } else {
                canvas.drawText(ellipsize(suggestWords.get(i), tp, r.width() - dp(10)), r.centerX(), ty, tp);
            }
        }
        drawExpandChevron(canvas);

        if (langToast != null && now < langToastUntil) {
            float tw = langToastPaint.measureText(langToast) + dp(24);
            float th = dp(28);
            float cx = getWidth() / 2f;
            float cy = suggestH + keyboardH / 2f;
            RectF toast = new RectF(cx - tw / 2f, cy - th / 2f, cx + tw / 2f, cy + th / 2f);
            Paint toastBg = chipPaint;
            canvas.drawRoundRect(toast, dp(8), dp(8), toastBg);
            float ty = toast.centerY() - (langToastPaint.descent() + langToastPaint.ascent()) / 2f;
            langToastPaint.setColor(lightTheme ? 0xFF1C1C1E : 0xFFF2F2F7);
            canvas.drawText(langToast, cx, ty, langToastPaint);
        }
    }

    private boolean isSpecial(String label) {
        return "⌫".equals(label) || "↵".equals(label) || "⇧".equals(label)
                || "123".equals(label) || "ABC".equals(label) || "#+=".equals(label)
                || "␣".equals(label) || ",".equals(label) || ".".equals(label)
                || "<".equals(label) || ">".equals(label) || "😊".equals(label);
    }

    private float textSizeFor(String label) {
        if ("␣".equals(label)) return dp(13);
        if ("123".equals(label) || "ABC".equals(label) || "#+=".equals(label)) return dp(13);
        if ("⇧".equals(label) || "⌫".equals(label) || "↵".equals(label)) return dp(16);
        if (",".equals(label) || ".".equals(label)) return dp(18);
        if ("😊".equals(label) || isEmojiGlyph(label)) return dp(20);
        return dp(18);
    }

    private static boolean isEmojiGlyph(String label) {
        if (label == null || label.isEmpty()) return false;
        int cp = label.codePointAt(0);
        return cp > 0x238C;
    }

    private String displayLabel(String label) {
        switch (label) {
            case "␣": return english ? "English" : "Русский";
            case "123": return "123";
            case "ABC": return "ABC";
            case "#+=": return "#+=";
            case "⇧": return "⇧";
            case "⌫": return "⌫";
            case "↵": return "↵";
            case "😊": return "😊";
            default:
                if (page == 0 && (shift || caps) && label.length() == 1 && Character.isLetter(label.charAt(0))) {
                    return label.toUpperCase(Locale.ROOT);
                }
                return label;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        final int action = event.getActionMasked();

        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                // A second finger used to be dropped. Finish the held key, then take the new one.
                if (activePointerId != MotionEvent.INVALID_POINTER_ID) {
                    finishHeldPress(lastTouchX, lastTouchY);
                }
                int idx = event.getActionIndex();
                activePointerId = event.getPointerId(idx);
                downX = event.getX(idx);
                downY = event.getY(idx);
                lastTouchX = downX;
                lastTouchY = downY;
                pressDownAt = SystemClock.uptimeMillis();
                pressTravel = 0f;
                committedOnDown = false;
                spaceSwiped = false;
                spaceTracking = false;
                spaceDragDx = 0f;
                spaceDownAt = pressDownAt;
                backspaceTracking = false;
                backspaceDidFull = false;
                systemBtnPressed = false;
                normalBtnTracking = false;
                normalBtnDidHold = false;
                expandPressed = false;
                aiCardPressed = false;
                handler.removeCallbacks(backspaceLongPress);
                handler.removeCallbacks(normalHold);
                handler.removeCallbacks(altLongPress);
                altTracking = false;
                altFired = false;
                altKey = null;
                altChoices = null;
                altIndex = 0;

                if (systemBtn.contains(downX, downY)) {
                    systemBtnPressed = true;
                    normalBtnTracking = true;
                    pressedKey = null;
                    // Hold ~280ms → freeze zone radius (no IME switch).
                    handler.postDelayed(normalHold, 280);
                    invalidate();
                    return true;
                }

                if (expandBtn.contains(downX, downY)) {
                    expandPressed = true;
                    pressedKey = null;
                    invalidate();
                    return true;
                }

                if (aiPanelOpen && aiCard.contains(downX, downY)) {
                    aiCardPressed = true;
                    pressedKey = null;
                    invalidate();
                    return true;
                }

                int sug = hitSuggestion(downX, downY);
                if (sug >= 0) {
                    pressedKey = null;
                    invalidate();
                    return true;
                }

                Key hit = hardHit(downX, downY);
                pressedKey = hit;
                spaceTracking = hit != null && "␣".equals(hit.label);
                if (hit != null && "⌫".equals(hit.label)) {
                    backspaceTracking = true;
                    // Hold ~0.4s → wipe ALL text (not one-by-one).
                    handler.postDelayed(backspaceLongPress, 400);
                } else if (hit != null && !"␣".equals(hit.label)
                        && downY >= suggestH + panelH) {
                    // Insert on press so fast typing is not waiting for the finger to lift.
                    commitAt(downX, downY);
                    committedOnDown = true;
                    if (chosenKey != null && canLongPress(chosenKey.label)) {
                        altTracking = true;
                        altKey = chosenKey;
                        altDownX = downX;
                        handler.postDelayed(altLongPress, 380);
                    }
                }
                if (hit != null) hapticTap();
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                int idx = event.findPointerIndex(activePointerId);
                if (idx < 0) return true;
                float x = event.getX(idx);
                float y = event.getY(idx);
                lastTouchX = x;
                lastTouchY = y;
                pressTravel = Math.max(pressTravel, (float) Math.hypot(x - downX, y - downY));

                if (spaceTracking) {
                    spaceDragDx = x - downX;
                    if (Math.abs(spaceDragDx) > dp(28)) {
                        spaceSwiped = true;
                    }
                    invalidate();
                    return true;
                }

                if (altTracking) {
                    if (!altFired && Math.hypot(x - downX, y - downY) > dp(14)) {
                        handler.removeCallbacks(altLongPress);
                        altTracking = false;
                        altKey = null;
                    } else if (altFired && altChoices != null && altChoices.length > 1) {
                        altIndex = altIndexFor(x);
                        invalidate();
                        return true;
                    } else if (altFired) {
                        return true;
                    }
                }

                if (backspaceTracking) {
                    Key under = hardHit(x, y);
                    if (under == null || !"⌫".equals(under.label)) {
                        // slid off delete — cancel full wipe
                        handler.removeCallbacks(backspaceLongPress);
                        backspaceTracking = false;
                        pressedKey = under;
                        invalidate();
                    }
                    return true;
                }

                if (normalBtnTracking) {
                    if (!systemBtn.contains(x, y)) {
                        handler.removeCallbacks(normalHold);
                        normalBtnTracking = false;
                        systemBtnPressed = false;
                        // If hold already fired, sticky freeze state is kept.
                        invalidate();
                    }
                    return true;
                }

                Key under = hardHit(x, y);
                if (under != pressedKey) {
                    pressedKey = under;
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                int lifted = event.getPointerId(event.getActionIndex());
                // An older finger lifting after rollover must not type the newer key again.
                if (lifted != activePointerId) return true;
                int idx = event.findPointerIndex(activePointerId);
                if (idx < 0) {
                    activePointerId = MotionEvent.INVALID_POINTER_ID;
                    pressedKey = null;
                    handler.removeCallbacks(backspaceLongPress);
                    backspaceTracking = false;
                    committedOnDown = false;
                    invalidate();
                    return true;
                }
                float x = event.getX(idx);
                float y = event.getY(idx);
                lastTouchX = x;
                lastTouchY = y;
                pressTravel = Math.max(pressTravel, (float) Math.hypot(x - downX, y - downY));
                activePointerId = MotionEvent.INVALID_POINTER_ID;
                pressedKey = null;
                handler.removeCallbacks(backspaceLongPress);
                handler.removeCallbacks(normalHold);
                handler.removeCallbacks(altLongPress);

                if (expandPressed) {
                    boolean tap = expandBtn.contains(x, y) && Math.hypot(x - downX, y - downY) < dp(24);
                    expandPressed = false;
                    if (tap) toggleAiPanel();
                    invalidate();
                    return true;
                }

                if (aiCardPressed) {
                    boolean tap = aiCard.contains(x, y) && Math.hypot(x - downX, y - downY) < dp(24);
                    aiCardPressed = false;
                    if (tap) applyPlaceholderSuggestion();
                    invalidate();
                    return true;
                }

                if (systemBtnPressed || normalBtnTracking) {
                    boolean didHold = normalBtnDidHold;
                    systemBtnPressed = false;
                    normalBtnTracking = false;
                    normalBtnDidHold = false;
                    // Short tap: do NOT switch to system keyboard.
                    // Hold toggles sticky radius freeze (label → «Фикс.»).
                    if (didHold) {
                        // freeze state already toggled in normalHold
                    } else if (zoneFrozen) {
                        // tap while frozen → unfreeze
                        zoneFrozen = false;
                        langToast = "Зона динамо";
                        langToastUntil = SystemClock.uptimeMillis() + 700;
                        scheduleFlashClear(700);
                    }
                    invalidate();
                    return true;
                }

                int sug = hitSuggestion(downX, downY);
                if (sug >= 0 && Math.hypot(x - downX, y - downY) < dp(24)) {
                    if (aiPanelOpen) {
                        aiPanelOpen = false;
                        requestLayout();
                    }
                    if (suggestionsMatchCurrent() && sug < suggestWords.size()) {
                        commitSuggestion(suggestWords.get(sug), suggestKinds.get(sug));
                    }
                    spaceTracking = false;
                    backspaceTracking = false;
                    invalidate();
                    return true;
                }

                if (spaceTracking) {
                    float dx = x - downX;
                    long dt = Math.max(1L, SystemClock.uptimeMillis() - spaceDownAt);
                    float speed = Math.abs(dx) / dt;
                    boolean swipe = spaceSwiped || Math.abs(dx) > dp(36)
                            || (Math.abs(dx) > dp(18) && speed > 0.45f);
                    spaceTracking = false;
                    spaceSwiped = false;
                    if (swipe) {
                        startLanguageSwitch(dx < 0 ? -1f : 1f);
                    } else {
                        spaceDragDx = 0f;
                        commitAt(downX, downY);
                    }
                    invalidate();
                    return true;
                }

                if (altFired && altChoices != null && altChoices.length > 0) {
                    String out = altChoices[Math.max(0, Math.min(altIndex, altChoices.length - 1))];
                    altFired = false;
                    altTracking = false;
                    altChoices = null;
                    if (listener != null) listener.onKey(out);
                    if (shift && !caps) shift = false;
                    refreshSuggestions();
                    invalidate();
                    return true;
                }
                altTracking = false;
                altKey = null;

                if (backspaceTracking) {
                    boolean full = backspaceDidFull;
                    backspaceTracking = false;
                    backspaceDidFull = false;
                    if (!full) {
                        // short tap → one char
                        commitAt(downX, downY);
                    } else {
                        scheduleFlashClear(1800);
                    }
                    invalidate();
                    return true;
                }

                if (committedOnDown) {
                    committedOnDown = false;
                    invalidate();
                    return true;
                }
                if (y < suggestH + panelH || downY < suggestH + panelH) {
                    invalidate();
                    return true;
                }
                commitAt(x, y);
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                activePointerId = MotionEvent.INVALID_POINTER_ID;
                pressedKey = null;
                spaceTracking = false;
                spaceSwiped = false;
                spaceDragDx = 0f;
                backspaceTracking = false;
                backspaceDidFull = false;
                committedOnDown = false;
                systemBtnPressed = false;
                expandPressed = false;
                aiCardPressed = false;
                normalBtnTracking = false;
                normalBtnDidHold = false;
                // keep zoneFrozen sticky across cancel of other gestures
                handler.removeCallbacks(backspaceLongPress);
                handler.removeCallbacks(normalHold);
                handler.removeCallbacks(altLongPress);
                altTracking = false;
                altFired = false;
                altKey = null;
                altChoices = null;
                scheduleFlashClear(0);
                invalidate();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void drawReplaceSwap(Canvas canvas, RectF r, Paint tp, float ty) {
        float t = Math.min(1f, (SystemClock.uptimeMillis() - replaceStart) / (float) REPLACE_MS);
        // Quiet ease: old word slips left and fades, new word arrives from the right.
        float slide = dp(7) * t;
        int oldAlpha = tp.getAlpha();
        tp.setAlpha(Math.round(oldAlpha * (1f - t)));
        canvas.drawText(ellipsize(replaceFrom, tp, r.width() - dp(10)), r.centerX() - slide, ty, tp);
        tp.setAlpha(Math.round(oldAlpha * t));
        canvas.drawText(ellipsize(replaceTo, tp, r.width() - dp(10)), r.centerX() + dp(7) - slide, ty, tp);
        tp.setAlpha(oldAlpha);
    }

    private void toggleAiPanel() {
        aiPanelOpen = !aiPanelOpen;
        requestLayout();
        invalidate();
    }

    private void drawExpandChevron(Canvas canvas) {
        if (expandBtn.isEmpty()) return;
        if (expandPressed) {
            canvas.drawRoundRect(expandBtn, dp(8), dp(8), keyPressPaint);
        }
        float cx = expandBtn.centerX();
        float cy = expandBtn.centerY();
        float arm = dp(5.5f);
        Path chev = new Path();
        if (aiPanelOpen) {
            chev.moveTo(cx - arm, cy + arm * 0.35f);
            chev.lineTo(cx, cy - arm * 0.55f);
            chev.lineTo(cx + arm, cy + arm * 0.35f);
        } else {
            chev.moveTo(cx - arm, cy - arm * 0.35f);
            chev.lineTo(cx, cy + arm * 0.55f);
            chev.lineTo(cx + arm, cy - arm * 0.35f);
        }
        Paint stroke = chipTextPaint;
        int oldStyle = stroke.getStyle() == Paint.Style.STROKE ? 1 : 0;
        float oldWidth = stroke.getStrokeWidth();
        Paint.Cap oldCap = stroke.getStrokeCap();
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(dp(1.7f));
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        canvas.drawPath(chev, stroke);
        stroke.setStyle(Paint.Style.FILL);
        stroke.setStrokeWidth(oldWidth);
        if (oldCap != null) stroke.setStrokeCap(oldCap);
        if (oldStyle == 1) stroke.setStyle(Paint.Style.STROKE);
    }

    private void drawAiPanel(Canvas canvas) {
        float top = suggestH;
        canvas.drawRect(0, top, getWidth(), top + panelH, barPaint);
        float pad = dp(10);
        RectF card = new RectF(pad, top + dp(8), getWidth() - pad, top + panelH - dp(8));
        aiCard.set(card);
        canvas.drawRoundRect(card, dp(10), dp(10), aiCardPressed ? keyPressPaint : chipPaint);
        chipTextPaint.setTextAlign(Paint.Align.LEFT);
        chipTextPaint.setTextSize(dp(14));
        float tx = card.left + dp(12);
        float titleY = card.top + dp(22);
        canvas.drawText("Морфология · ИИ", tx, titleY, chipTextPaint);
        int old = hintPaint.getAlpha();
        hintPaint.setTextAlign(Paint.Align.LEFT);
        hintPaint.setTextSize(dp(12));
        hintPaint.setAlpha(200);
        canvas.drawText("Скоро · место под исправление", tx, titleY + dp(18), hintPaint);
        hintPaint.setAlpha(old);
        hintPaint.setTextAlign(Paint.Align.CENTER);
        chipTextPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawLine(0, top + panelH, getWidth(), top + panelH, dividerPaint);
    }

    private int hitSuggestion(float x, float y) {
        for (int i = 0; i < suggestHit.size(); i++) {
            if (suggestHit.get(i).contains(x, y)) return i;
        }
        return -1;
    }

    private boolean canLongPress(String label) {
        if (label == null || page == 3) return false;
        return LongPressMap.hasAlternates(label, shift || caps);
    }

    private int altIndexFor(float x) {
        if (altChoices == null || altChoices.length <= 1 || altKey == null) return 0;
        float cell = dp(34);
        float total = cell * altChoices.length;
        float left = altKey.cx - total / 2f;
        int idx = (int) Math.floor((x - left) / cell);
        if (idx < 0) return 0;
        if (idx >= altChoices.length) return altChoices.length - 1;
        return idx;
    }

    private void drawAltPopup(Canvas canvas) {
        float cell = dp(34);
        float h = dp(40);
        float total = cell * altChoices.length;
        float left = altKey.cx - total / 2f;
        if (left < dp(4)) left = dp(4);
        if (left + total > getWidth() - dp(4)) left = getWidth() - dp(4) - total;
        float top = altKey.bounds.top - h - dp(6);
        if (top < suggestH + dp(2)) top = altKey.bounds.bottom + dp(4);
        RectF box = new RectF(left, top, left + total, top + h);
        canvas.drawRoundRect(box, dp(8), dp(8), chipPaint);
        textPaint.setTextSize(dp(18));
        for (int i = 0; i < altChoices.length; i++) {
            float cx = left + cell * i + cell / 2f;
            if (i == altIndex) {
                RectF hi = new RectF(left + cell * i + dp(2), top + dp(3), left + cell * (i + 1) - dp(2), top + h - dp(3));
                canvas.drawRoundRect(hi, dp(6), dp(6), keyPressPaint);
            }
            float ty = box.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f;
            canvas.drawText(altChoices[i], cx, ty, textPaint);
        }
    }

    private void applyPlaceholderSuggestion() {
        if (!suggestionsMatchCurrent()) return;
        String word = suggestionToApply();
        if (word == null) return;
        int kind = WordDictionary.KIND_CORRECT;
        for (int i = 0; i < suggestWords.size(); i++) {
            if (word.equals(suggestWords.get(i))) {
                kind = suggestKinds.get(i);
                break;
            }
        }
        if (aiPanelOpen) {
            aiPanelOpen = false;
            requestLayout();
        }
        commitSuggestion(word, kind);
    }

    /** A real chip already on the strip. Never invents a correction. */
    private String suggestionToApply() {
        if (listener == null) return null;
        String prefix = safe(listener.currentWordPrefix());
        if (prefix.isEmpty()) return null;
        String complete = null;
        for (int i = 0; i < suggestWords.size(); i++) {
            String w = suggestWords.get(i);
            int kind = i < suggestKinds.size() ? suggestKinds.get(i) : WordDictionary.KIND_COMPLETE;
            if (w == null || w.equalsIgnoreCase(prefix)) continue;
            if (kind == WordDictionary.KIND_CORRECT) return w;
            if (kind == WordDictionary.KIND_COMPLETE && complete == null) complete = w;
        }
        return complete;
    }

    /**
     * Space accepts the top correction when the typed token is not a word.
     * Completions stay on the strip: «приве» + space stays «приве».
     */
    private boolean applySpaceCorrection() {
        if (listener == null || page != 0) return false;
        String prefix = safe(listener.currentWordPrefix());
        if (prefix.length() < 3) return false;
        WordDictionary ready = dict;
        // Form list not ready: typing stays unchanged.
        if (ready == null || !ready.formsReady(english)) return false;
        if (ready.contains(prefix, english) || ready.isUserWord(prefix, english)) return false;
        String sentence = safe(listener.sentenceBeforeCursor());
        if (suggestionsMatchCurrent()) {
            if (applyCorrectionFrom(prefix, suggestWords, suggestKinds)) return true;
        }
        // Strip is late. Compute now only when the lookup is the bounded index.
        if (!ready.lookupFast(english)) return false;
        List<WordDictionary.Suggestion> found;
        try {
            found = ready.suggestDetailed(prefix, sentence, english, 3);
        } catch (Throwable t) {
            WordDictionary.logError("Space correction lookup failed", t);
            return false;
        }
        if (found == null) return false;
        List<String> words = new ArrayList<>();
        List<Integer> kinds = new ArrayList<>();
        for (WordDictionary.Suggestion s : found) {
            if (s == null || s.word == null) continue;
            words.add(s.word);
            kinds.add(s.kind);
        }
        return applyCorrectionFrom(prefix, words, kinds);
    }

    private boolean applyCorrectionFrom(String prefix, List<String> words, List<Integer> kinds) {
        for (int i = 0; i < words.size(); i++) {
            int kind = i < kinds.size() ? kinds.get(i) : WordDictionary.KIND_COMPLETE;
            String word = words.get(i);
            if (kind != WordDictionary.KIND_CORRECT || word == null) continue;
            if (word.equalsIgnoreCase(prefix)) continue;
            commitSuggestion(word, kind);
            return true;
        }
        return false;
    }

    private void commitSuggestion(String word, int kind) {
        if (listener == null || word == null) return;
        String prefix = safe(listener.currentWordPrefix());
        boolean swap = !prefix.isEmpty()
                && !prefix.equals(word)
                && kind != WordDictionary.KIND_NEXT
                && kind != WordDictionary.KIND_TYPED;
        if (swap) {
            replaceFrom = prefix;
            replaceTo = word;
            replaceStart = SystemClock.uptimeMillis();
            listener.replaceCurrentWordAnimated(word);
            handler.postDelayed(replaceTick, 16);
        } else {
            listener.replaceCurrentWord(word);
        }
        if (shift && !caps) shift = false;
        refreshSuggestions();
    }

    private final Runnable replaceTick = new Runnable() {
        @Override public void run() {
            if (replaceTo == null) return;
            long elapsed = SystemClock.uptimeMillis() - replaceStart;
            invalidate();
            if (elapsed < REPLACE_MS) handler.postDelayed(this, 16);
            else {
                replaceFrom = null;
                replaceTo = null;
            }
        }
    };

    private void startLanguageSwitch(float dir) {
        outgoingKeys.clear();
        for (Key k : keys) {
            outgoingKeys.add(copyKey(k));
        }
        english = !english;
        saveLang();
        shift = false;
        page = 0;
        spaceDragDx = 0f;
        layoutAnimDir = dir;
        layoutAnimating = true;
        layoutAnimT = 0f;
        layoutAnimStart = SystemClock.uptimeMillis();
        langStripUntil = layoutAnimStart + 520;
        handler.removeCallbacks(layoutAnimTick);
        handler.removeCallbacks(langStripClear);
        handler.post(layoutAnimTick);
        handler.postDelayed(langStripClear, 520);
        if (getWidth() > 0) {
            layoutKeys(getWidth(), (int) keyboardH);
            layoutSuggestionHits();
        }
        refreshSuggestions();
        invalidate();
    }

    private static Key copyKey(Key src) {
        Key k = new Key();
        k.label = src.label;
        k.bounds.set(src.bounds);
        k.cx = src.cx;
        k.cy = src.cy;
        k.halfW = src.halfW;
        k.halfH = src.halfH;
        return k;
    }

    private static String langName(boolean en) {
        return en ? "English" : "Русский";
    }

    private void drawKeyList(Canvas canvas, List<Key> list, float alpha, float dx, long now, boolean outgoing) {
        if (alpha <= 0.01f) return;
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255f)));
        float radius = dp(6);
        canvas.save();
        canvas.translate(dx, 0);
        for (Key k : list) {
            boolean press = !outgoing && (k == pressedKey || (k == chosenKey && now < flashUntil));
            Paint fill = fillFor(k, press);
            int oldFill = fill.getAlpha();
            fill.setAlpha(a);
            canvas.drawRoundRect(k.bounds, radius, radius, fill);
            fill.setAlpha(oldFill);

            if ("␣".equals(k.label)) {
                drawSpaceContents(canvas, k, a, outgoing);
                continue;
            }

            String draw = displayLabel(k.label);
            boolean shiftGlyph = "⇧".equals(k.label) && (shift || caps) && !outgoing;
            Paint tp;
            if (shiftGlyph) {
                tp = specialPaint;
                tp.setColor(lightTheme ? 0xFFFFFFFF : 0xFF1C1C1E);
            } else if (isSpecial(k.label)) {
                tp = specialPaint;
            } else {
                tp = textPaint;
            }
            if (!shiftGlyph) specialPaint.setColor(specialTextColor);
            tp.setTextSize(textSizeFor(k.label));
            int old = tp.getAlpha();
            tp.setAlpha(a);
            float textY = k.cy - (tp.descent() + tp.ascent()) / 2f;
            canvas.drawText(draw, k.cx, textY, tp);
            tp.setAlpha(old);
        }
        canvas.restore();
    }

    private void drawSpaceContents(Canvas canvas, Key k, int alpha, boolean outgoing) {
        canvas.save();
        canvas.clipRect(k.bounds.left + dp(4), k.bounds.top, k.bounds.right - dp(4), k.bounds.bottom);

        hintPaint.setTextSize(dp(13));
        int old = hintPaint.getAlpha();
        hintPaint.setAlpha(alpha);
        float textY = k.cy - (hintPaint.descent() + hintPaint.ascent()) / 2f;

        boolean dragging = spaceTracking && !outgoing && !layoutAnimating;
        float span = Math.max(dp(72), k.bounds.width() * 0.55f);
        float drag = dragging ? spaceDragDx : 0f;
        if (drag > span) drag = span;
        if (drag < -span) drag = -span;

        String current = langName(outgoing ? !english : english);
        String other = langName(outgoing ? english : !english);
        // Finger drag slides the current language out and the other one in.
        canvas.drawText(current, k.cx + drag, textY, hintPaint);
        if (dragging && Math.abs(drag) > dp(4)) {
            float otherX = drag < 0 ? k.cx + drag + span : k.cx + drag - span;
            canvas.drawText(other, otherX, textY, hintPaint);
        }

        hintPaint.setAlpha(Math.round(alpha * 0.7f));
        hintPaint.setTextSize(dp(12));
        canvas.drawText("‹", k.bounds.left + dp(12), textY, hintPaint);
        canvas.drawText("›", k.bounds.right - dp(12), textY, hintPaint);
        hintPaint.setAlpha(old);
        canvas.restore();
    }

    private void drawLanguageStrip(Canvas canvas, long now) {
        Key space = null;
        for (Key k : keys) {
            if ("␣".equals(k.label)) {
                space = k;
                break;
            }
        }
        if (space == null) return;

        boolean previewOther = spaceTracking && Math.abs(spaceDragDx) > dp(18);
        String current = langName(english);
        String other = langName(!english);
        // Pair sits like SwiftKey: outgoing language on the swipe side, incoming beside it.
        String leftLabel = spaceDragDx > 0 ? current : other;
        String rightLabel = spaceDragDx > 0 ? other : current;
        if (!spaceTracking) {
            leftLabel = langName(!english);
            rightLabel = langName(english);
        }

        hintPaint.setTextSize(dp(12));
        float padX = dp(10);
        float gap = dp(12);
        float leftW = hintPaint.measureText(leftLabel);
        float rightW = hintPaint.measureText(rightLabel);
        float w = leftW + rightW + gap + dp(44);
        float h = dp(24);
        float cx = space.cx;
        // SwiftKey-style pill sits on the letter row just above the spacebar.
        float rowGap = dp(5);
        float rowH = space.bounds.height();
        float top = space.bounds.top - rowGap - rowH / 2f - h / 2f;
        RectF box = new RectF(cx - w / 2f, top, cx + w / 2f, top + h);
        int oldChip = chipPaint.getAlpha();
        chipPaint.setAlpha(spaceTracking ? 220 : 200);
        canvas.drawRoundRect(box, dp(8), dp(8), chipPaint);
        chipPaint.setAlpha(oldChip);

        float ty = box.centerY() - (hintPaint.descent() + hintPaint.ascent()) / 2f;
        int old = hintPaint.getAlpha();
        hintPaint.setAlpha(220);
        canvas.drawText("‹", box.left + padX, ty, hintPaint);
        canvas.drawText("›", box.right - padX, ty, hintPaint);

        boolean highlightOther = previewOther || !spaceTracking;
        float pairLeft = box.centerX() - (leftW + rightW + gap) / 2f;
        hintPaint.setAlpha(highlightOther ? 150 : 240);
        canvas.drawText(leftLabel, pairLeft + leftW / 2f, ty, hintPaint);
        hintPaint.setAlpha(highlightOther ? 240 : 150);
        canvas.drawText(rightLabel, pairLeft + leftW + gap + rightW / 2f, ty, hintPaint);
        hintPaint.setAlpha(old);
    }

    private void commitAt(float x, float y) {
        long now = SystemClock.uptimeMillis();
        boolean firstTap = !hasLast;
        float speed = 0f;
        if (pressDownAt > 0L) {
            float dt = Math.max(1f, now - pressDownAt);
            speed = pressTravel / dt;
        }
        lastX = x;
        lastY = y;
        lastT = now;
        hasLast = true;

        Key hit = hardHit(x, y);
        Pick pick = smartPick(x, y, speed, hit, firstTap);
        Key chose = pick.chose;
        if (chose == null) {
            invalidate();
            return;
        }

        chosenKey = chose;
        // Press highlight stays briefly, then fades (~2 sec max).
        scheduleFlashClear(1800);

        String label = chose.label;
        if ("123".equals(label)) {
            setPage(1);
            return;
        }
        if ("#+=".equals(label)) {
            setPage(2);
            return;
        }
        if ("ABC".equals(label)) {
            setPage(0);
            return;
        }
        if ("😊".equals(label) && page != 3) {
            setPage(3);
            return;
        }
        if ("⇧".equals(label)) {
            if (caps) {
                caps = false;
                shift = false;
            } else if (shift) {
                caps = true;
                shift = false;
            } else {
                shift = true;
            }
            invalidate();
            return;
        }

        String out = mapOutput(label);
        if (" ".equals(out) && applySpaceCorrection()) {
            if (shift && !caps) shift = false;
            refreshSuggestions();
            invalidate();
            return;
        }
        if (listener != null) listener.onKey(out);
        else refreshSuggestions();

        if (isLetter(label)) {
            calibrate(chose, x, y);
            if (shift && !caps) shift = false;
        }
        // onKey already refreshes the strip. A second pass only slows fast typing.
        invalidate();
    }

    /**
     * The previous finger is still down and a new one arrived.
     * Type the held key now so the new press is not dropped.
     */
    private void finishHeldPress(float x, float y) {
        handler.removeCallbacks(backspaceLongPress);
        handler.removeCallbacks(normalHold);
        handler.removeCallbacks(altLongPress);

        if (altFired && altChoices != null && altChoices.length > 0) {
            String out = altChoices[Math.max(0, Math.min(altIndex, altChoices.length - 1))];
            altFired = false;
            altTracking = false;
            altChoices = null;
            if (listener != null) listener.onKey(out);
            if (shift && !caps) shift = false;
            refreshSuggestions();
        } else if (spaceTracking) {
            float dx = x - downX;
            long dt = Math.max(1L, SystemClock.uptimeMillis() - spaceDownAt);
            float speed = Math.abs(dx) / dt;
            boolean swipe = spaceSwiped || Math.abs(dx) > dp(36)
                    || (Math.abs(dx) > dp(18) && speed > 0.45f);
            spaceTracking = false;
            spaceSwiped = false;
            if (swipe) {
                startLanguageSwitch(dx < 0 ? -1f : 1f);
            } else {
                spaceDragDx = 0f;
                commitAt(downX, downY);
            }
        } else if (backspaceTracking) {
            boolean full = backspaceDidFull;
            backspaceTracking = false;
            backspaceDidFull = false;
            if (!full) commitAt(downX, downY);
        } else if (!committedOnDown && pressedKey != null
                && !systemBtnPressed && !normalBtnTracking
                && !expandPressed && !aiCardPressed
                && downY >= suggestH + panelH) {
            commitAt(x, y);
        }

        committedOnDown = false;
        pressedKey = null;
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        spaceTracking = false;
        spaceSwiped = false;
        backspaceTracking = false;
        backspaceDidFull = false;
        systemBtnPressed = false;
        normalBtnTracking = false;
        normalBtnDidHold = false;
        expandPressed = false;
        aiCardPressed = false;
        altTracking = false;
        altFired = false;
        altKey = null;
        altChoices = null;
    }

    private String mapOutput(String label) {
        switch (label) {
            case "␣": return " ";
            case "↵": return "\n";
            case "⌫": return "⌫";
            default:
                if (page == 0 && (shift || caps) && label.length() == 1 && Character.isLetter(label.charAt(0))) {
                    return label.toUpperCase(Locale.ROOT);
                }
                return label;
        }
    }

    private boolean isLetter(String label) {
        return label.length() == 1 && Character.isLetter(label.charAt(0));
    }

    private Key hardHit(float x, float y) {
        // Prefer keys in keyboard area (ignore suggestion strip for key hits)
        Key best = null;
        float bestD = Float.MAX_VALUE;
        for (Key k : keys) {
            if (k.bounds.contains(x, y)) return k;
            float d = dist2(x, y, k.cx, k.cy);
            if (d < bestD) {
                bestD = d;
                best = k;
            }
        }
        return best;
    }

    private Pick smartPick(float x, float y, float speed, Key hard, boolean firstTap) {
        // Fast taps travel far between keys. That is not a sloppy finger, so it must not
        // inflate the zone. Speed comes from movement during this press only.
        // «Фикс.» keeps the radius at the saved zone width and does not grow it.
        float speedBoost = zoneFrozen ? 1f : (1f + Math.min(2.5f, speed * 18f) * speedForgive);
        float zoneMul = zoneWidth * speedBoost;
        if (firstTap) {
            zoneMul = Math.min(zoneMul, 1.05f);
        }
        float cx = x - (firstTap ? 0f : biasX);
        float cy = y - (firstTap ? 0f : biasY);

        if (hard != null && ("⌫".equals(hard.label) || "↵".equals(hard.label)
                || "␣".equals(hard.label) || "⇧".equals(hard.label)
                || "123".equals(hard.label) || "ABC".equals(hard.label) || "#+=".equals(hard.label)
                || "😊".equals(hard.label))) {
            Pick p = new Pick();
            p.chose = hard;
            p.zoneMul = zoneMul;
            return p;
        }

        // On symbol pages, use hard hit / nearest (no letter soft-zone).
        if (page != 0) {
            Pick p = new Pick();
            p.chose = hard;
            p.zoneMul = zoneMul;
            return p;
        }

        // Finger clearly inside a key → trust geometry (fixes first-click letter swap).
        // Soft zone may only override when finger is near edge / between keys.
        if (hard != null && hard.bounds.contains(x, y)) {
            float insetX = hard.halfW * 0.22f;
            float insetY = hard.halfH * 0.22f;
            boolean deepInside = x >= hard.bounds.left + insetX && x <= hard.bounds.right - insetX
                    && y >= hard.bounds.top + insetY && y <= hard.bounds.bottom - insetY;
            // Center of the key stays geometric. An edge tap can still be corrected.
            if (firstTap || deepInside) {
                Pick p = new Pick();
                p.chose = hard;
                p.zoneMul = zoneMul;
                return p;
            }
        }

        String prefix = listener != null ? safe(listener.currentWordPrefix()) : "";
        Map<String, Float> freq = english ? FREQ_EN : FREQ_RU;
        Map<Character, Float> nextBoosts = dict != null ? dict.nextLetterBoostMap(prefix, english) : null;

        Key best = null;
        float bestScore = -Float.MAX_VALUE;
        float hardScore = -Float.MAX_VALUE;
        for (Key k : keys) {
            if ("⌫".equals(k.label) || "↵".equals(k.label) || "␣".equals(k.label)
                    || "⇧".equals(k.label) || "123".equals(k.label) || "ABC".equals(k.label)
                    || "#+=".equals(k.label) || "😊".equals(k.label)) continue;

            float dx = (cx - k.cx) / (k.halfW * zoneMul);
            float dy = (cy - k.cy) / (k.halfH * zoneMul);
            float nd2 = dx * dx + dy * dy;
            if (nd2 > 2.8f) continue;

            float base = freq.containsKey(k.label) ? freq.get(k.label) : 0.05f;
            // Tone down frequency bias so rare letters aren't stolen on near-misses.
            float freqPow = firstTap ? freqWeight * 0.25f : freqWeight;
            float slangBoost = 0f;
            if (k.label.length() == 1 && dict != null) {
                char ch = Character.toLowerCase(k.label.charAt(0));
                float next = 0f;
                if (nextBoosts != null) {
                    Float direct = nextBoosts.get(ch);
                    if (direct != null) next = direct;
                    else {
                        Float folded = nextBoosts.get(WordDictionary.foldChar(ch));
                        if (folded != null) next = folded;
                    }
                }
                slangBoost = 0.15f * dict.letterBoost(ch, english) + 0.55f * next;
            }
            float score = (float) ((Math.pow(base, Math.max(0.01f, freqPow)) + slangBoost) / (nd2 + 0.08f));
            if (hard != null && k == hard) hardScore = score;
            if (score > bestScore) {
                bestScore = score;
                best = k;
            }
        }

        // Prefer geometric key unless another candidate is clearly better.
        Key chose = best != null ? best : hard;
        if (hard != null && chose != null && chose != hard && hardScore > 0f) {
            if (bestScore < hardScore * 1.35f) {
                chose = hard;
            }
        }

        Pick p = new Pick();
        p.chose = chose;
        p.zoneMul = zoneMul;
        return p;
    }

    private void calibrate(Key chose, float x, float y) {
        if (calibRate <= 0f) return;
        float errX = x - chose.cx;
        float errY = y - chose.cy;
        biasX = biasX * (1f - calibRate) + errX * calibRate;
        biasY = biasY * (1f - calibRate) + errY * calibRate;
        saveBias();
    }

    private Paint fillFor(Key k, boolean press) {
        if (press) return keyPressPaint;
        if ("⇧".equals(k.label) && (shift || caps)) return shiftOnPaint;
        if ("↵".equals(k.label)) return enterKeyPaint;
        if ("␣".equals(k.label)) return spaceKeyPaint;
        if (isFunctionKey(k.label)) return specialKeyPaint;
        return keyPaint;
    }

    private boolean isFunctionKey(String label) {
        return "⌫".equals(label) || "⇧".equals(label) || "↵".equals(label)
                || "123".equals(label) || "ABC".equals(label) || "#+=".equals(label)
                || "😊".equals(label);
    }

    private static String ellipsize(String text, Paint paint, float maxW) {
        if (text == null) return "";
        if (paint.measureText(text) <= maxW) return text;
        String ell = "…";
        int end = text.length();
        while (end > 0 && paint.measureText(text.substring(0, end) + ell) > maxW) end--;
        return end <= 0 ? ell : text.substring(0, end) + ell;
    }

    private static float dist2(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2;
        float dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    private static class Key {
        String label;
        final RectF bounds = new RectF();
        float cx, cy, halfW, halfH;
    }

    private static class Pick {
        Key chose;
        float zoneMul;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        suggestGeneration.incrementAndGet();
    }
}

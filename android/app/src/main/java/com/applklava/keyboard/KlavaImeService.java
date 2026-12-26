package com.applklava.keyboard;

import android.graphics.Color;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;

import androidx.core.view.ViewCompat;

public class KlavaImeService extends InputMethodService implements KlavaKeyboardView.Listener {

    private KlavaKeyboardView keyboardView;
    private String lastSuggestPrefix;
    private String lastSuggestSentence;
    private final Handler replaceHandler = new Handler(Looper.getMainLooper());
    private boolean replaceRunning;
    private String replaceTarget;
    private long replaceStarted;
    private static final long REPLACE_MS = 190L;

    private final Runnable replaceStep = new Runnable() {
        @Override public void run() {
            if (!replaceRunning || replaceTarget == null) return;
            InputConnection ic = getCurrentInputConnection();
            if (ic == null) {
                replaceRunning = false;
                return;
            }
            float t = Math.min(1f, (SystemClock.uptimeMillis() - replaceStarted) / (float) REPLACE_MS);
            String prefix = currentWordPrefix();
            if (t < 0.5f) {
                // Soft mark, then the current letters fade. The word stays until the swap.
                showComposing(ic, prefix.isEmpty() ? replaceTarget : prefix, 1f - t * 1.6f, true);
                replaceHandler.postDelayed(this, 16);
            } else if (t < 1f) {
                showComposing(ic, replaceTarget, (t - 0.5f) * 2f, false);
                replaceHandler.postDelayed(this, 16);
            } else {
                finishReplace(ic);
            }
        }
    };

    @Override
    public View onCreateInputView() {
        keyboardView = new KlavaKeyboardView(this);
        keyboardView.setListener(this);
        ViewCompat.requestApplyInsets(keyboardView);
        return keyboardView;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        if (keyboardView != null) {
            ViewCompat.requestApplyInsets(keyboardView);
            keyboardView.reloadPrefs();
            rememberSuggestionQuery();
        }
    }

    @Override
    public void onUpdateSelection(int oldSelStart, int oldSelEnd, int newSelStart, int newSelEnd,
                                  int candidatesStart, int candidatesEnd) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd);
        refreshSuggestionsIfTextChanged();
    }

    /** Skip the second suggestion pass that follows a key whose text did not change. */
    private void refreshSuggestionsIfTextChanged() {
        if (keyboardView == null) return;
        String prefix = currentWordPrefix();
        String sentence = sentenceBeforeCursor();
        if (prefix.equals(lastSuggestPrefix == null ? "" : lastSuggestPrefix)
                && sentence.equals(lastSuggestSentence == null ? "" : lastSuggestSentence)
                && lastSuggestPrefix != null) {
            return;
        }
        lastSuggestPrefix = prefix;
        lastSuggestSentence = sentence;
        keyboardView.refreshSuggestions();
    }

    private void refreshSuggestionsNow() {
        if (keyboardView == null) return;
        rememberSuggestionQuery();
        keyboardView.refreshSuggestions();
    }

    private void rememberSuggestionQuery() {
        lastSuggestPrefix = currentWordPrefix();
        lastSuggestSentence = sentenceBeforeCursor();
    }

    @Override
    public boolean onEvaluateFullscreenMode() {
        return false;
    }

    @Override
    public String currentWordPrefix() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return "";
        CharSequence before = ic.getTextBeforeCursor(64, 0);
        if (before == null || before.length() == 0) return "";
        String s = before.toString();
        int i = s.length() - 1;
        while (i >= 0) {
            char c = s.charAt(i);
            if (Character.isLetter(c) || c == '\'' || c == '-' || c == 'ё' || c == 'Ё') {
                i--;
            } else {
                break;
            }
        }
        return s.substring(i + 1);
    }

    @Override
    public String sentenceBeforeCursor() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return "";
        // Enough context for full-sentence aware replacement.
        CharSequence before = ic.getTextBeforeCursor(240, 0);
        if (before == null || before.length() == 0) return "";
        String s = before.toString();
        // Prefer current sentence (after .!? or newline).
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

    @Override
    public void replaceCurrentWord(String word) {
        cancelReplace(false);
        commitReplacement(word);
    }

    @Override
    public void replaceCurrentWordAnimated(String word) {
        if (word == null || word.isEmpty()) return;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        cancelReplace(false);
        String prefix = currentWordPrefix();
        if (prefix.isEmpty() || prefix.equals(word)) {
            commitReplacement(word);
            return;
        }
        replaceRunning = true;
        replaceTarget = word;
        replaceStarted = SystemClock.uptimeMillis();
        ic.beginBatchEdit();
        try {
            int end = selectionEnd(ic);
            int start = Math.max(0, end - prefix.length());
            ic.setComposingRegion(start, end);
            showComposing(ic, prefix, 1f, true);
        } finally {
            ic.endBatchEdit();
        }
        replaceHandler.postDelayed(replaceStep, 16);
    }

    private void showComposing(InputConnection ic, String text, float alpha, boolean marked) {
        if (text == null) text = "";
        int a = Math.max(36, Math.min(255, Math.round(255 * alpha)));
        SpannableString span = new SpannableString(text);
        boolean light = getSharedPreferences("applklava", MODE_PRIVATE).getBoolean("lightTheme", false);
        int rgb = light ? 0x1C1C1E : 0xF2F2F7;
        int fg = Color.argb(a, Color.red(rgb), Color.green(rgb), Color.blue(rgb));
        span.setSpan(new ForegroundColorSpan(fg), 0, span.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (marked && span.length() > 0) {
            span.setSpan(new BackgroundColorSpan(Color.argb(48, 174, 174, 178)),
                    0, span.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        ic.setComposingText(span, 1);
    }

    private void finishReplace(InputConnection ic) {
        String word = replaceTarget;
        replaceRunning = false;
        replaceTarget = null;
        replaceHandler.removeCallbacks(replaceStep);
        if (word == null) return;
        ic.beginBatchEdit();
        try {
            ic.commitText(word + " ", 1);
            ic.finishComposingText();
        } finally {
            ic.endBatchEdit();
        }
        refreshSuggestionsNow();
    }

    private void cancelReplace(boolean commitPending) {
        if (!replaceRunning) return;
        replaceHandler.removeCallbacks(replaceStep);
        String word = replaceTarget;
        replaceRunning = false;
        replaceTarget = null;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (commitPending && word != null) {
            finishReplaceKeep(ic, word);
        } else {
            ic.finishComposingText();
        }
    }

    private void finishReplaceKeep(InputConnection ic, String word) {
        ic.beginBatchEdit();
        try {
            ic.commitText(word + " ", 1);
            ic.finishComposingText();
        } finally {
            ic.endBatchEdit();
        }
    }

    private int selectionEnd(InputConnection ic) {
        ExtractedText et = ic.getExtractedText(new ExtractedTextRequest(), 0);
        if (et != null) return Math.min(et.selectionStart, et.selectionEnd);
        // getTextBeforeCursor is capped, so a short read is not the cursor offset in a long field.
        CharSequence before = ic.getTextBeforeCursor(100000, 0);
        return before == null ? 0 : before.length();
    }

    private void commitReplacement(String word) {
        if (word == null || word.isEmpty()) return;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        String prefix = currentWordPrefix();
        ic.beginBatchEdit();
        try {
            if (prefix.length() > 0) {
                ic.deleteSurroundingText(prefix.length(), 0);
            }
            ic.commitText(word + " ", 1);
        } finally {
            ic.endBatchEdit();
        }
        refreshSuggestionsNow();
    }

    @Override
    public void onDeleteAll() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ic.beginBatchEdit();
        try {
            CharSequence selected = ic.getSelectedText(0);
            if (selected != null && selected.length() > 0) {
                ic.commitText("", 1);
            }
            ExtractedText et = ic.getExtractedText(new ExtractedTextRequest(), 0);
            if (et != null && et.text != null) {
                ic.setSelection(0, et.text.length());
                ic.commitText("", 1);
            } else {
                CharSequence before = ic.getTextBeforeCursor(100000, 0);
                CharSequence after = ic.getTextAfterCursor(100000, 0);
                int b = before != null ? before.length() : 0;
                int a = after != null ? after.length() : 0;
                ic.deleteSurroundingText(b, a);
            }
        } finally {
            ic.endBatchEdit();
        }
        refreshSuggestionsNow();
    }

    /** Delete one user-visible character, including emoji surrogate pairs. */
    private static void deleteLastGrapheme(InputConnection ic) {
        CharSequence before = ic.getTextBeforeCursor(16, 0);
        if (before == null || before.length() == 0) {
            ic.deleteSurroundingText(1, 0);
            return;
        }
        int n = before.length();
        int cut = n - 1;
        if (cut > 0 && Character.isLowSurrogate(before.charAt(cut))
                && Character.isHighSurrogate(before.charAt(cut - 1))) {
            cut--;
        }
        // Variation selector / ZWJ sequences: keep deleting joiners with the glyph.
        while (cut > 0) {
            char c = before.charAt(cut - 1);
            if (c == '\u200D' || c == '\uFE0F' || c == '\uFE0E') {
                cut--;
                if (cut > 0 && Character.isLowSurrogate(before.charAt(cut))
                        && Character.isHighSurrogate(before.charAt(cut - 1))) {
                    cut--;
                }
            } else {
                break;
            }
        }
        ic.deleteSurroundingText(n - cut, 0);
    }

    @Override
    public void onKey(String label) {
        if (replaceRunning) cancelReplace(true);
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;

        if ("⌫".equals(label)) {
            CharSequence selected = ic.getSelectedText(0);
            if (selected != null && selected.length() > 0) {
                ic.commitText("", 1);
            } else {
                deleteLastGrapheme(ic);
            }
            refreshSuggestionsNow();
            return;
        }

        if ("\n".equals(label)) {
            EditorInfo ei = getCurrentInputEditorInfo();
            int ime = ei != null ? ei.imeOptions : 0;
            int action = ime & EditorInfo.IME_MASK_ACTION;
            if (action == EditorInfo.IME_ACTION_GO
                    || action == EditorInfo.IME_ACTION_SEARCH
                    || action == EditorInfo.IME_ACTION_SEND
                    || action == EditorInfo.IME_ACTION_DONE
                    || action == EditorInfo.IME_ACTION_NEXT) {
                ic.performEditorAction(action);
            } else {
                ic.commitText("\n", 1);
            }
            refreshSuggestionsNow();
            return;
        }

        ic.commitText(label, 1);
        refreshSuggestionsNow();
    }

    @Override
    public void onSwitchToSystem() {
        // Kept for compatibility; «Обыч.» no longer switches IME.
        boolean switched = false;
        try {
            switched = switchToPreviousInputMethod();
        } catch (Throwable ignored) {
            switched = false;
        }
        if (!switched) {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showInputMethodPicker();
            }
        }
    }

    @Override
    public void onOpenSettings() {
        // reserved
    }
}

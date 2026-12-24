package com.applklava.keyboard;

import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;

import androidx.core.view.ViewCompat;

public class KlavaImeService extends InputMethodService implements KlavaKeyboardView.Listener {

    private KlavaKeyboardView keyboardView;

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
            keyboardView.refreshSuggestions();
        }
    }

    @Override
    public void onUpdateSelection(int oldSelStart, int oldSelEnd, int newSelStart, int newSelEnd,
                                  int candidatesStart, int candidatesEnd) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd);
        if (keyboardView != null) {
            keyboardView.refreshSuggestions();
        }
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
        if (keyboardView != null) keyboardView.refreshSuggestions();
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
        if (keyboardView != null) keyboardView.refreshSuggestions();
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
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;

        if ("⌫".equals(label)) {
            CharSequence selected = ic.getSelectedText(0);
            if (selected != null && selected.length() > 0) {
                ic.commitText("", 1);
            } else {
                deleteLastGrapheme(ic);
            }
            if (keyboardView != null) keyboardView.refreshSuggestions();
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
            if (keyboardView != null) keyboardView.refreshSuggestions();
            return;
        }

        ic.commitText(label, 1);
        if (keyboardView != null) keyboardView.refreshSuggestions();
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

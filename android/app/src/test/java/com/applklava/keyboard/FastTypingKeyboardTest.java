package com.applklava.keyboard;

import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Drives the real keyboard view with touch events.
 * Fast taps and overlapping fingers must not drop characters.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class FastTypingKeyboardTest {

    private KlavaKeyboardView view;
    private final List<String> typed = new ArrayList<>();

    @Before
    public void setUp() {
        view = new KlavaKeyboardView(RuntimeEnvironment.getApplication());
        view.setListener(new KlavaKeyboardView.Listener() {
            @Override public void onKey(String label) { typed.add(label); }
            @Override public void onSwitchToSystem() {}
            @Override public void onOpenSettings() {}
            @Override public String currentWordPrefix() { return joinLetters(); }
            @Override public String sentenceBeforeCursor() { return String.join("", typed); }
            @Override public void replaceCurrentWord(String word) {}
            @Override public void replaceCurrentWordAnimated(String word) {}
            @Override public void onDeleteAll() { typed.clear(); }
        });
        int width = View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY);
        int height = View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY);
        view.measure(width, height);
        view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
        assertNotNull("keyboard must layout letter keys", view.keyCenterForTest("п"));
    }

    @Test
    public void rapidSequentialTapsKeepEveryLetter() {
        String word = "приветкакдела";
        for (int i = 0; i < word.length(); i++) {
            tap(String.valueOf(word.charAt(i)));
        }
        assertEquals(word, String.join("", typed));
    }

    @Test
    public void repeatedLetterIsNotCollapsed() {
        tap("л");
        tap("л");
        tap("а");
        assertEquals("лла", String.join("", typed));
    }

    @Test
    public void overlappingFingersTypeBothLettersInPressOrder() {
        float[] first = center("п");
        float[] second = center("р");
        long t = SystemClock.uptimeMillis();
        send(MotionEvent.ACTION_DOWN, t, pointer(0, first));
        send(event(MotionEvent.ACTION_POINTER_DOWN, t + 8, 1,
                pointer(0, first), pointer(1, second)));
        send(event(MotionEvent.ACTION_POINTER_UP, t + 16, 1,
                pointer(0, first), pointer(1, second)));
        send(MotionEvent.ACTION_UP, t + 20, pointer(0, first));
        assertEquals("пр", String.join("", typed));
    }

    @Test
    public void secondFingerDoesNotRetypeWhenTheFirstLifts() {
        float[] first = center("к");
        float[] second = center("а");
        long t = SystemClock.uptimeMillis();
        send(MotionEvent.ACTION_DOWN, t, pointer(0, first));
        send(event(MotionEvent.ACTION_POINTER_DOWN, t + 5, 1,
                pointer(0, first), pointer(1, second)));
        // Older finger lifts while the newer one is still down.
        send(event(MotionEvent.ACTION_POINTER_UP, t + 9, 0,
                pointer(0, first), pointer(1, second)));
        send(MotionEvent.ACTION_UP, t + 14, pointer(1, second));
        assertEquals("ка", String.join("", typed));
    }

    @Test
    public void spaceAndLettersSurviveAFastPhrase() {
        tap("д");
        tap("а");
        tap("␣");
        tap("н");
        tap("е");
        tap("т");
        assertEquals("да нет", String.join("", typed));
    }

    @Test
    public void letterPressedBeforeSpaceLiftsStillKeepsTheSpace() {
        float[] space = center("␣");
        float[] letter = center("н");
        tap("д");
        tap("а");
        long t = SystemClock.uptimeMillis();
        send(MotionEvent.ACTION_DOWN, t, pointer(0, space));
        send(event(MotionEvent.ACTION_POINTER_DOWN, t + 6, 1,
                pointer(0, space), pointer(1, letter)));
        send(event(MotionEvent.ACTION_POINTER_UP, t + 10, 0,
                pointer(0, space), pointer(1, letter)));
        send(MotionEvent.ACTION_UP, t + 14, pointer(1, letter));
        assertEquals("да н", String.join("", typed));
    }

    @Test
    public void fastBackspaceRemovesOneCharacterPerTap() {
        tap("д");
        tap("а");
        tap("⌫");
        tap("⌫");
        assertEquals(List.of("д", "а", "⌫", "⌫"), typed);
    }

    @Test
    public void fortyFastTapsLoseNothing() {
        String alphabet = "йцукенгшщзхфывапролджэ";
        StringBuilder expected = new StringBuilder();
        for (int i = 0; i < 40; i++) {
            String letter = String.valueOf(alphabet.charAt(i % alphabet.length()));
            tap(letter);
            expected.append(letter);
        }
        assertEquals(40, typed.size());
        assertEquals(expected.toString(), String.join("", typed));
    }

    @Test
    public void fixModeStillTypesEveryLetter() {
        holdFixButton();
        String word = "проверка";
        for (int i = 0; i < word.length(); i++) {
            tap(String.valueOf(word.charAt(i)));
        }
        assertEquals(word, String.join("", typed));
    }

    private void holdFixButton() {
        // The fix chip sits in the suggestion row. Hold past 280 ms, then release.
        float x = 30f;
        float y = 16f;
        long t = SystemClock.uptimeMillis();
        send(MotionEvent.ACTION_DOWN, t, pointer(0, new float[]{x, y}));
        org.robolectric.shadows.ShadowLooper.idleMainLooper(320, java.util.concurrent.TimeUnit.MILLISECONDS);
        send(MotionEvent.ACTION_UP, t + 340, pointer(0, new float[]{x, y}));
        assertTrue("fix hold must not type a letter", typed.isEmpty());
    }

    private void tap(String label) {
        float[] c = center(label);
        long t = SystemClock.uptimeMillis();
        send(MotionEvent.ACTION_DOWN, t, pointer(0, c));
        send(MotionEvent.ACTION_UP, t + 4, pointer(0, c));
    }

    private float[] center(String label) {
        float[] c = view.keyCenterForTest(label);
        assertNotNull("missing key " + label, c);
        return c;
    }

    private String joinLetters() {
        StringBuilder sb = new StringBuilder();
        for (String s : typed) {
            if (s.length() == 1 && Character.isLetter(s.charAt(0))) sb.append(s);
            else sb.setLength(0);
        }
        return sb.toString();
    }

    private static final class Ptr {
        final int id;
        final float x;
        final float y;
        Ptr(int id, float[] c) {
            this.id = id;
            this.x = c[0];
            this.y = c[1];
        }
    }

    private static Ptr pointer(int id, float[] c) {
        return new Ptr(id, c);
    }

    private void send(int action, long time, Ptr... pointers) {
        send(event(action, time, 0, pointers));
    }

    private void send(MotionEvent event) {
        view.dispatchTouchEvent(event);
        event.recycle();
    }

    private static MotionEvent event(int action, long time, int actionIndex, Ptr... pointers) {
        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[pointers.length];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[pointers.length];
        for (int i = 0; i < pointers.length; i++) {
            props[i] = new MotionEvent.PointerProperties();
            props[i].id = pointers[i].id;
            props[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[i] = new MotionEvent.PointerCoords();
            coords[i].x = pointers[i].x;
            coords[i].y = pointers[i].y;
            coords[i].pressure = 1f;
            coords[i].size = 1f;
        }
        int masked = action;
        if (pointers.length > 1 && (action == MotionEvent.ACTION_POINTER_DOWN
                || action == MotionEvent.ACTION_POINTER_UP)) {
            masked = action | (actionIndex << MotionEvent.ACTION_POINTER_INDEX_SHIFT);
        }
        return MotionEvent.obtain(time, time, masked, pointers.length, props, coords,
                0, 0, 1f, 1f, 0, 0, 0, 0);
    }
}

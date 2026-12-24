package com.applklava.keyboard;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

public class SetupActivity extends AppCompatActivity {

    private TextView statusText;
    private TextView zoneVal;
    private SharedPreferences prefs;
    private boolean light;

    private int bg;
    private int card;
    private int field;
    private int text;
    private int muted;
    private int primary;
    private int quiet;
    private int onPrimary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_setup);

        prefs = getSharedPreferences("applklava", MODE_PRIVATE);
        statusText = findViewById(R.id.statusText);
        zoneVal = findViewById(R.id.zoneVal);
        EditText testField = findViewById(R.id.testField);
        Button btnEnable = findViewById(R.id.btnEnable);
        Button btnChoose = findViewById(R.id.btnChoose);
        Button btnPicker = findViewById(R.id.btnPicker);
        SeekBar zoneBar = findViewById(R.id.zoneBar);
        CheckBox chkHaptic = findViewById(R.id.chkHaptic);
        Button btnThemeDark = findViewById(R.id.btnThemeDark);
        Button btnThemeLight = findViewById(R.id.btnThemeLight);
        EditText dictField = findViewById(R.id.dictField);
        Button btnDictAdd = findViewById(R.id.btnDictAdd);

        applyChrome();
        keepFieldsAboveKeyboard(testField, dictField);

        float zone = prefs.getFloat("zoneWidth", 1.45f);
        zoneBar.setMax(120);
        zoneBar.setProgress(Math.round((zone - 1.0f) * 100f));
        zoneVal.setText(String.format("%.2f×", zone));

        zoneBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float v = 1.0f + progress / 100f;
                zoneVal.setText(String.format("%.2f×", v));
                if (fromUser) prefs.edit().putFloat("zoneWidth", v).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnEnable.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
            } catch (Exception e) {
                Toast.makeText(this, "Открой Настройки → Язык и ввод → Клавиатура", Toast.LENGTH_LONG).show();
            }
        });

        btnChoose.setOnClickListener(v -> showPicker());
        btnPicker.setOnClickListener(v -> showPicker());


        chkHaptic.setChecked(prefs.getBoolean("haptic", true));
        chkHaptic.setOnCheckedChangeListener((buttonView, isChecked) ->
                prefs.edit().putBoolean("haptic", isChecked).apply());

        btnThemeDark.setOnClickListener(v -> {
            prefs.edit().putBoolean("lightTheme", false).apply();
            applyChrome();
        });
        btnThemeLight.setOnClickListener(v -> {
            prefs.edit().putBoolean("lightTheme", true).apply();
            applyChrome();
        });

        btnDictAdd.setOnClickListener(v -> addDictWord(dictField));
        dictField.setOnEditorActionListener((v, actionId, event) -> {
            addDictWord(dictField);
            return true;
        });
        renderDictList();
    }

    /** targetSdk 36 draws edge-to-edge, so the IME overlays unless we pad and scroll. */
    private void keepFieldsAboveKeyboard(EditText testField, EditText dictField) {
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        final ScrollView scroll = findViewById(R.id.setupScroll);
        final int baseLeft = scroll.getPaddingLeft();
        final int baseTop = scroll.getPaddingTop();
        final int baseRight = scroll.getPaddingRight();
        final int baseBottom = scroll.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(scroll, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            int bottom = Math.max(bars.bottom, ime.bottom);
            v.setPadding(baseLeft, baseTop + bars.top, baseRight, baseBottom + bottom);
            if (ime.bottom > 0) revealFocusedField();
            return insets;
        });
        ViewCompat.requestApplyInsets(scroll);

        testField.setOnFocusChangeListener((v, has) -> {
            if (has) scroll.post(this::revealFocusedField);
        });
        dictField.setOnFocusChangeListener((v, has) -> {
            if (has) scroll.post(this::revealFocusedField);
        });
        testField.setOnClickListener(v -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(testField, InputMethodManager.SHOW_IMPLICIT);
            scroll.post(this::revealFocusedField);
        });
    }

    private void revealFocusedField() {
        View focused = getCurrentFocus();
        if (!(focused instanceof EditText)) return;
        ScrollView scroll = findViewById(R.id.setupScroll);
        LinearLayout root = findViewById(R.id.setupRoot);
        Rect rect = new Rect();
        focused.getDrawingRect(rect);
        root.offsetDescendantRectToMyCoords(focused, rect);
        if (focused.getId() == R.id.dictField) {
            View list = findViewById(R.id.dictList);
            Rect listRect = new Rect();
            list.getDrawingRect(listRect);
            root.offsetDescendantRectToMyCoords(list, listRect);
            rect.bottom = Math.max(rect.bottom, listRect.bottom);
            rect.top = Math.max(0, rect.top - dpInt(8));
        } else {
            rect.inset(0, -dpInt(12));
        }
        rect.bottom += dpInt(16);
        root.requestRectangleOnScreen(rect, true);
        scroll.requestChildRectangleOnScreen(root, rect, true);
    }

    private void applyChrome() {
        light = prefs.getBoolean("lightTheme", false);
        if (light) {
            bg = 0xFFF2F2F7;
            card = 0xFFFFFFFF;
            field = 0xFFFFFFFF;
            text = 0xFF1C1C1E;
            muted = 0xFF636366;
            primary = 0xFF5B7C99;
            quiet = 0xFFE5E5EA;
            onPrimary = 0xFFFFFFFF;
        } else {
            bg = 0xFF1C1C1E;
            card = 0xFF2C2C2E;
            field = 0xFF2C2C2E;
            text = 0xFFF2F2F7;
            muted = 0xFFAEAEB2;
            primary = 0xFF3D4C63;
            quiet = 0xFF3A3A3C;
            onPrimary = 0xFFFFFFFF;
        }

        Window window = getWindow();
        window.setStatusBarColor(bg);
        window.setNavigationBarColor(bg);
        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(window, window.getDecorView());
        if (bars != null) {
            bars.setAppearanceLightStatusBars(light);
            bars.setAppearanceLightNavigationBars(light);
        }

        ScrollView scroll = findViewById(R.id.setupScroll);
        scroll.setBackgroundColor(bg);
        findViewById(R.id.setupRoot).setBackgroundColor(bg);

        tintText(R.id.setupTitle, text);
        tintText(R.id.setupSubtitle, muted);
        tintText(R.id.statusText, text);
        tintText(R.id.labelTest, text);
        tintText(R.id.labelZone, text);
        tintText(R.id.zoneHint, muted);
        tintText(R.id.zoneVal, text);
        tintText(R.id.labelKeys, text);
        tintText(R.id.hapticLabel, text);
        tintText(R.id.labelTheme, muted);
        tintText(R.id.labelDict, text);
        tintText(R.id.dictHint, muted);
        tintText(R.id.setupHelp, muted);

        paintRound(statusText, card);
        paintRound(findViewById(R.id.hapticRow), card);
        paintField(findViewById(R.id.testField));
        paintField(findViewById(R.id.dictField));

        paintPrimary(findViewById(R.id.btnEnable));
        paintPrimary(findViewById(R.id.btnChoose));
        paintQuiet(findViewById(R.id.btnPicker));
        paintPrimary(findViewById(R.id.btnDictAdd));

        boolean lightOn = light;
        paintThemeButton(findViewById(R.id.btnThemeDark), !lightOn);
        paintThemeButton(findViewById(R.id.btnThemeLight), lightOn);

        CheckBox chk = findViewById(R.id.chkHaptic);
        chk.setButtonTintList(ColorStateList.valueOf(text));

        renderDictList();
    }

    private void tintText(int id, int color) {
        TextView tv = findViewById(id);
        if (tv != null) tv.setTextColor(color);
    }

    private void paintField(EditText edit) {
        paintRound(edit, field);
        edit.setTextColor(text);
        edit.setHintTextColor(muted);
    }

    private void paintPrimary(Button btn) {
        paintRound(btn, primary);
        btn.setTextColor(onPrimary);
        btn.setBackgroundTintList(null);
    }

    private void paintQuiet(Button btn) {
        paintRound(btn, quiet);
        btn.setTextColor(text);
        btn.setBackgroundTintList(null);
    }

    private void paintThemeButton(Button btn, boolean selected) {
        if (selected) paintPrimary(btn);
        else paintQuiet(btn);
    }

    private void paintRound(View view, int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(12));
        view.setBackground(d);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private void addDictWord(EditText field) {
        UserLexicon lex = currentLexicon();
        String raw = field.getText() == null ? "" : field.getText().toString();
        if (!lex.add(raw)) {
            Toast.makeText(this, "Не получилось добавить слово", Toast.LENGTH_SHORT).show();
            return;
        }
        prefs.edit().putString("userWords", lex.save()).apply();
        field.setText("");
        renderDictList();
    }

    private UserLexicon currentLexicon() {
        UserLexicon lex = new UserLexicon();
        lex.load(prefs.getString("userWords", ""));
        return lex;
    }

    private void renderDictList() {
        LinearLayout list = findViewById(R.id.dictList);
        if (list == null) return;
        list.removeAllViews();
        UserLexicon lex = currentLexicon();
        if (lex.size() == 0) {
            TextView empty = new TextView(this);
            empty.setText("Пока пусто");
            empty.setTextColor(muted);
            empty.setTextSize(14);
            empty.setPadding(dpInt(2), dpInt(8), 0, dpInt(4));
            list.addView(empty);
            return;
        }
        int rowH = dpInt(48);
        for (String word : lex.all()) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(round(card));
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, rowH);
            rowLp.topMargin = dpInt(6);
            row.setLayoutParams(rowLp);
            row.setPadding(dpInt(14), 0, dpInt(6), 0);

            TextView label = new TextView(this);
            label.setText(word);
            label.setTextColor(text);
            label.setTextSize(16);
            label.setGravity(Gravity.CENTER_VERTICAL);
            label.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

            Button del = new Button(this);
            del.setText("Удалить");
            del.setAllCaps(false);
            del.setTextSize(14);
            del.setTextColor(text);
            del.setBackground(round(quiet));
            del.setBackgroundTintList(null);
            del.setMinWidth(0);
            del.setMinimumWidth(0);
            del.setMinHeight(0);
            del.setMinimumHeight(0);
            del.setPadding(dpInt(10), 0, dpInt(10), 0);
            del.setStateListAnimator(null);
            LinearLayout.LayoutParams delLp = new LinearLayout.LayoutParams(dpInt(96), dpInt(36));
            del.setLayoutParams(delLp);
            del.setOnClickListener(v -> {
                UserLexicon next = currentLexicon();
                next.remove(word);
                prefs.edit().putString("userWords", next.save()).apply();
                renderDictList();
            });

            row.addView(label);
            row.addView(del);
            list.addView(row);
        }
    }

    private GradientDrawable round(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(12));
        return d;
    }

    private int dpInt(float v) {
        return Math.round(dp(v));
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyChrome();
        refreshStatus();
    }

    private void showPicker() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showInputMethodPicker();
    }

    private void refreshStatus() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        boolean enabled = false;
        if (imm != null) {
            String id = getPackageName() + "/.KlavaImeService";
            String id2 = getPackageName() + "/" + KlavaImeService.class.getName();
            for (android.view.inputmethod.InputMethodInfo info : imm.getEnabledInputMethodList()) {
                String iid = info.getId();
                if (iid.equals(id) || iid.equals(id2) || iid.contains("KlavaImeService")) {
                    enabled = true;
                    break;
                }
            }
        }

        String current = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        boolean selected = current != null && current.contains("KlavaImeService");

        if (!enabled) {
            statusText.setText("1) Включи «ApplKlava» в списке клавиатур\n2) Затем выбери её как текущую");
        } else if (!selected) {
            statusText.setText("Клавиатура включена. Нажми «Выбрать ApplKlava» и укажи её.");
        } else {
            statusText.setText("Готово: ApplKlava — текущая клавиатура.\nЗажми «Обыч.» — фикс. радиус зоны.");
        }
        statusText.setTextColor(text);
    }
}

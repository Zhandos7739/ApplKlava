package com.applklava.keyboard;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class SetupActivity extends AppCompatActivity {

    private TextView statusText;
    private TextView zoneVal;
    private SharedPreferences prefs;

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

        testField.setOnClickListener(v -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(testField, InputMethodManager.SHOW_IMPLICIT);
        });

        chkHaptic.setChecked(prefs.getBoolean("haptic", true));
        chkHaptic.setOnCheckedChangeListener((buttonView, isChecked) ->
                prefs.edit().putBoolean("haptic", isChecked).apply());

        refreshThemeButtons(btnThemeDark, btnThemeLight);
        btnThemeDark.setOnClickListener(v -> {
            prefs.edit().putBoolean("lightTheme", false).apply();
            refreshThemeButtons(btnThemeDark, btnThemeLight);
        });
        btnThemeLight.setOnClickListener(v -> {
            prefs.edit().putBoolean("lightTheme", true).apply();
            refreshThemeButtons(btnThemeDark, btnThemeLight);
        });

        btnDictAdd.setOnClickListener(v -> addDictWord(dictField));
        dictField.setOnEditorActionListener((v, actionId, event) -> {
            addDictWord(dictField);
            return true;
        });
        renderDictList();
    }

    private void refreshThemeButtons(Button dark, Button light) {
        boolean lightOn = prefs.getBoolean("lightTheme", false);
        dark.setBackgroundTintList(android.content.res.ColorStateList.valueOf(lightOn ? 0xFF274066 : 0xFF3DD6C6));
        light.setBackgroundTintList(android.content.res.ColorStateList.valueOf(lightOn ? 0xFF3DD6C6 : 0xFF274066));
        dark.setTextColor(lightOn ? 0xFFE8F1FF : 0xFF041018);
        light.setTextColor(lightOn ? 0xFF041018 : 0xFFE8F1FF);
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
        list.removeAllViews();
        UserLexicon lex = currentLexicon();
        if (lex.size() == 0) {
            TextView empty = new TextView(this);
            empty.setText("Пока пусто");
            empty.setTextColor(0xFF8AA0BD);
            empty.setPadding(0, 8, 0, 8);
            list.addView(empty);
            return;
        }
        for (String word : lex.all()) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, 6, 0, 6);

            TextView label = new TextView(this);
            label.setText(word);
            label.setTextColor(0xFFE8F1FF);
            label.setTextSize(16);
            label.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            Button del = new Button(this);
            del.setText("Удалить");
            del.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF274066));
            del.setTextColor(0xFFE8F1FF);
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

    @Override
    protected void onResume() {
        super.onResume();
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
            statusText.setText("Готово: ApplKlava — текущая клавиатура.\nЗажми «Обыч.» — фикс. радиус зоны (не системная клава).");
        }
    }
}

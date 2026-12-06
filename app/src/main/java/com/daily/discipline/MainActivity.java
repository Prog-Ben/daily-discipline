package com.daily.discipline;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String PREFS = "daily_discipline";
    private static final String DATE_KEY = "saved_day";
    private static final String CHECK_PREFIX = "habit_";
    private static final String CUSTOM_COUNT = "custom_count";
    private static final String CUSTOM_PREFIX = "custom_";
    private static final String CUSTOM_CHECK_PREFIX = "custom_check_";

    private static final String[] DEFAULT_HABITS = {
        "Be truthful (no lying)",
        "Overcome laziness",
        "Stay calm",
        "Talk less; listen more",
        "Save money",
        "Pray 5 times",
        "Read the Quran",
        "Recite daily duas",
        "Control emotions",
        "Control feelings",
        "React less; think first",
        "Stay physically fit",
        "Do morning exercise",
        "Avoid vulgar words (online and offline)",
        "Study for 5 hours"
    };

    private final List<String> habits = new ArrayList<>();
    private final List<CheckBox> boxes = new ArrayList<>();

    private android.content.SharedPreferences prefs;
    private LinearLayout list;
    private TextView progressText;
    private TextView percentText;
    private android.widget.ProgressBar progressBar;
    private TextView dateText;
    private EditText addInput;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable midnightCheck = new Runnable() {
        @Override public void run() {
            ensureToday();
            loadChecks();
            refreshProgress();
            scheduleNextMidnight();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        loadHabits();
        ensureToday();
        buildScreen();
        scheduleNextMidnight();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ensureToday();
        if (list != null) loadChecks();
        if (progressText != null) refreshProgress();
        scheduleNextMidnight();
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(midnightCheck);
    }

    @Override
    public void onBackPressed() {
        // Minimize to the background instead of closing, so the app
        // stays running and reopens right where you left it.
        moveTaskToBack(true);
    }

    private String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
    }

    private String checkKey(int i) {
        if (i < DEFAULT_HABITS.length) return CHECK_PREFIX + i;
        return CUSTOM_CHECK_PREFIX + (i - DEFAULT_HABITS.length);
    }

    private void loadHabits() {
        habits.clear();
        for (String h : DEFAULT_HABITS) habits.add(h);
        int n = prefs.getInt(CUSTOM_COUNT, 0);
        for (int k = 0; k < n; k++) {
            String custom = prefs.getString(CUSTOM_PREFIX + k, "");
            if (custom != null && !custom.trim().isEmpty()) habits.add(custom);
        }
    }

    private void ensureToday() {
        String currentDay = today();
        String savedDay = prefs.getString(DATE_KEY, "");
        if (!currentDay.equals(savedDay)) {
            android.content.SharedPreferences.Editor editor = prefs.edit();
            editor.putString(DATE_KEY, currentDay);
            for (int i = 0; i < habits.size(); i++) editor.putBoolean(checkKey(i), false);
            editor.apply();
        }
    }

    private void scheduleNextMidnight() {
        handler.removeCallbacks(midnightCheck);
        Calendar next = Calendar.getInstance();
        next.add(Calendar.DAY_OF_YEAR, 1);
        next.set(Calendar.HOUR_OF_DAY, 0);
        next.set(Calendar.MINUTE, 0);
        next.set(Calendar.SECOND, 1);
        next.set(Calendar.MILLISECOND, 0);
        long delay = Math.max(1000, next.getTimeInMillis() - System.currentTimeMillis());
        handler.postDelayed(midnightCheck, delay);
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFFF8F6F1);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(22), dp(28), dp(22), dp(28));
        scroll.addView(page);

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        page.addView(topBar);

        TextView title = new TextView(this);
        title.setText("Daily Discipline");
        title.setTextColor(0xFF1F2937);
        title.setTextSize(27);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        topBar.addView(title, titleParams);

        percentText = new TextView(this);
        percentText.setTextColor(0xFF0D9488);
        percentText.setTextSize(20);
        percentText.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        topBar.addView(percentText);

        progressBar = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(habits.size());
        progressBar.setProgress(0);
        progressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(0xFF0D9488));
        progressBar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFE5E0D8));
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(8));
        barParams.setMargins(0, dp(10), 0, dp(4));
        page.addView(progressBar, barParams);

        dateText = new TextView(this);
        dateText.setTextColor(Color.DKGRAY);
        dateText.setTextSize(13);
        dateText.setPadding(0, dp(5), 0, dp(18));
        page.addView(dateText);

        progressText = new TextView(this);
        progressText.setTextColor(0xFF1F2937);
        progressText.setTextSize(16);
        progressText.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        progressText.setPadding(0, 0, 0, dp(14));
        page.addView(progressText);

        TextView resetNote = new TextView(this);
        resetNote.setText("Your checklist resets automatically every day at 12:00 AM.");
        resetNote.setTextColor(Color.GRAY);
        resetNote.setTextSize(13);
        resetNote.setPadding(0, 0, 0, dp(18));
        page.addView(resetNote);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        page.addView(list);
        buildList();

        LinearLayout addRow = new LinearLayout(this);
        addRow.setOrientation(LinearLayout.HORIZONTAL);
        addRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams addRowParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT);
        addRowParams.setMargins(0, dp(6), 0, 0);
        page.addView(addRow, addRowParams);

        addInput = new EditText(this);
        addInput.setHint("Add a new habit…");
        addInput.setTextColor(0xFF1F2937);
        addInput.setHintTextColor(0xFF9CA3AF);
        addInput.setTextSize(16);
        addInput.setBackground(cardBackground(false));
        addInput.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        inputParams.setMargins(0, 0, dp(10), 0);
        addRow.addView(addInput, inputParams);

        Button addButton = new Button(this);
        addButton.setText("Add");
        addButton.setTextColor(Color.WHITE);
        addButton.setTextSize(16);
        addButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        addButton.setBackground(addButtonBackground());
        addButton.setPadding(dp(20), dp(12), dp(20), dp(12));
        addButton.setOnClickListener(v -> {
            String text = addInput.getText().toString().trim();
            if (text.isEmpty()) return;
            int n = prefs.getInt(CUSTOM_COUNT, 0);
            android.content.SharedPreferences.Editor editor = prefs.edit();
            editor.putString(CUSTOM_PREFIX + n, text);
            editor.putInt(CUSTOM_COUNT, n + 1);
            editor.putBoolean(CUSTOM_CHECK_PREFIX + n, false);
            editor.apply();
            loadHabits();
            buildList();
            refreshProgress();
            addInput.setText("");
        });
        addRow.addView(addButton);

        TextView footer = new TextView(this);
        footer.setText("Small steps. Every day.");
        footer.setTextColor(Color.GRAY);
        footer.setTextSize(13);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(24), 0, dp(8));
        page.addView(footer);

        setContentView(scroll);
        updateDate();
        refreshProgress();
    }

    private void buildList() {
        if (list == null) return;
        list.removeAllViews();
        boxes.clear();
        for (int i = 0; i < habits.size(); i++) {
            final int index = i;
            final LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(6), dp(14), dp(6));
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
            cardParams.setMargins(0, 0, 0, dp(10));
            list.addView(card, cardParams);

            final CheckBox cb = new CheckBox(this);
            cb.setText(habits.get(i));
            cb.setTextColor(0xFF1F2937);
            cb.setTextSize(16);
            cb.setMinHeight(dp(52));
            cb.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFF0D9488));
            cb.setPadding(dp(2), dp(5), dp(2), dp(5));
            LinearLayout.LayoutParams cbParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            card.addView(cb, cbParams);
            cb.setOnCheckedChangeListener((button, checked) -> {
                prefs.edit().putBoolean(checkKey(index), checked).apply();
                card.setBackground(cardBackground(checked));
                cb.setPaintFlags(checked
                    ? cb.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
                    : cb.getPaintFlags() & ~android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                cb.setTextColor(checked ? 0xFF6B7280 : 0xFF1F2937);
                refreshProgress();
            });
            cb.setChecked(prefs.getBoolean(checkKey(i), false));
            boxes.add(cb);
        }
        if (progressBar != null) progressBar.setMax(habits.size());
    }

    private android.graphics.drawable.GradientDrawable cardBackground(boolean done) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setCornerRadius(dp(16));
        d.setColor(done ? 0xFFE0F2EE : Color.WHITE);
        d.setStroke(dp(1), done ? 0xFFBFE3DC : 0xFFEAE6DF);
        return d;
    }

    private android.graphics.drawable.GradientDrawable addButtonBackground() {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setCornerRadius(dp(16));
        d.setColor(0xFF0D9488);
        return d;
    }

    private void loadChecks() {
        for (int i = 0; i < boxes.size(); i++) {
            if (boxes.get(i) != null) boxes.get(i).setChecked(prefs.getBoolean(checkKey(i), false));
        }
        updateDate();
    }

    private void updateDate() {
        if (dateText != null) {
            dateText.setText(new SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(new Date()));
        }
    }

    private void refreshProgress() {
        if (progressText == null) return;
        int count = 0;
        for (int i = 0; i < habits.size(); i++) {
            boolean checked;
            if (i < boxes.size() && boxes.get(i) != null) {
                checked = boxes.get(i).isChecked();
            } else {
                checked = prefs.getBoolean(checkKey(i), false);
            }
            if (checked) count++;
        }
        int percent = habits.isEmpty() ? 0 : (int) Math.round(count * 100.0 / habits.size());
        progressText.setText(count + " / " + habits.size() + " completed");
        if (percentText != null) percentText.setText(percent + "%");
        if (progressBar != null) {
            progressBar.setMax(habits.size());
            progressBar.setProgress(count);
        }
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}

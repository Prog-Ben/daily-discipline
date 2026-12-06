package com.daily.discipline;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String PREFS = "daily_discipline";
    private static final String DATE_KEY = "saved_day";
    private static final String CHECK_PREFIX = "habit_";

    private final String[] habits = {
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

    private android.content.SharedPreferences prefs;
    private LinearLayout list;
    private TextView progressText;
    private TextView dateText;
    private final CheckBox[] boxes = new CheckBox[15];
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

    private String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
    }

    private void ensureToday() {
        String currentDay = today();
        String savedDay = prefs.getString(DATE_KEY, "");
        if (!currentDay.equals(savedDay)) {
            android.content.SharedPreferences.Editor editor = prefs.edit();
            editor.putString(DATE_KEY, currentDay);
            for (int i = 0; i < habits.length; i++) editor.putBoolean(CHECK_PREFIX + i, false);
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
        scroll.setBackgroundColor(Color.WHITE);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(22), dp(28), dp(22), dp(28));
        scroll.addView(page);

        TextView title = new TextView(this);
        title.setText("Daily Discipline");
        title.setTextColor(Color.BLACK);
        title.setTextSize(27);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        page.addView(title);

        dateText = new TextView(this);
        dateText.setTextColor(Color.DKGRAY);
        dateText.setTextSize(13);
        dateText.setPadding(0, dp(5), 0, dp(18));
        page.addView(dateText);

        progressText = new TextView(this);
        progressText.setTextColor(Color.BLACK);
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

        for (int i = 0; i < habits.length; i++) {
            final int index = i;
            CheckBox cb = new CheckBox(this);
            cb.setText(habits[i]);
            cb.setTextColor(Color.BLACK);
            cb.setTextSize(16);
            cb.setMinHeight(dp(52));
            cb.setButtonTintList(android.content.res.ColorStateList.valueOf(Color.BLACK));
            cb.setPadding(dp(2), dp(5), dp(2), dp(5));
            cb.setChecked(prefs.getBoolean(CHECK_PREFIX + i, false));
            cb.setOnCheckedChangeListener((button, checked) -> {
                prefs.edit().putBoolean(CHECK_PREFIX + index, checked).apply();
                refreshProgress();
            });
            boxes[i] = cb;
            list.addView(cb);
            View divider = new View(this);
            divider.setBackgroundColor(0xFFEAEAEA);
            list.addView(divider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        }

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

    private void loadChecks() {
        for (int i = 0; i < boxes.length; i++) {
            if (boxes[i] != null) boxes[i].setChecked(prefs.getBoolean(CHECK_PREFIX + i, false));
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
        for (int i = 0; i < habits.length; i++) {
            boolean checked = boxes[i] != null
                ? boxes[i].isChecked()
                : prefs.getBoolean(CHECK_PREFIX + i, false);
            if (checked) count++;
        }
        progressText.setText(count + " / " + habits.length + " completed");
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}

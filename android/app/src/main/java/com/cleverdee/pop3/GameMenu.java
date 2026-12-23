package com.cleverdee.pop3;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/* The in-game menu (SELECT+START, or the small button on the touch controls): a rounded panel over the paused
   game, in GameTheme's colours, one row per entry. A controller drives it with the d-pad or left stick, A to
   choose and B to close; a finger taps a row, or outside the panel to close. */
final class GameMenu extends Dialog {
    static final class Entry {
        final String label;
        final Runnable action;
        final boolean closes;
        TextView view;
        String note;
        Entry(String label, String note, boolean closes, Runnable action) {
            this.label = label; this.note = note; this.closes = closes; this.action = action;
        }
    }

    private final Activity mActivity;
    private final List<Entry> mEntries = new ArrayList<>();
    private boolean mStickHeld;
    private TextView mHint;

    GameMenu(Activity a) {
        super(a, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar);
        mActivity = a;
    }

    void add(String label, String note, boolean closes, Runnable action) {
        mEntries.add(new Entry(L.tr(label), note, closes, action));
    }

    private int dp(float v) { return Math.round(v * mActivity.getResources().getDisplayMetrics().density); }

    private static GradientDrawable box(int fill, int edge, int edgeWidth, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radius);
        if (edgeWidth > 0) g.setStroke(edgeWidth, edge);
        return g;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Window w = getWindow();
        w.setBackgroundDrawable(new ColorDrawable(GameTheme.SCRIM));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        w.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);

        FrameLayout root = new FrameLayout(mActivity);
        root.setOnClickListener(v -> dismiss());   /* outside the panel */

        LinearLayout panel = new LinearLayout(mActivity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(box(GameTheme.PANEL, GameTheme.PANEL_EDGE, dp(1.5f), dp(18)));
        panel.setPadding(dp(22), dp(18), dp(22), dp(16));
        panel.setClickable(true);   /* taps on the panel itself don't close it */
        /* the panel scrolls: nothing is cut when the content is taller than the screen (large font, long labels) */
        ScrollView scroll = new ScrollView(mActivity);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.addView(panel, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        int width = Math.min(dp(340), mActivity.getResources().getDisplayMetrics().widthPixels - dp(32));
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        sp.topMargin = dp(12);
        sp.bottomMargin = dp(12);
        root.addView(scroll, sp);

        TextView over = new TextView(mActivity);
        over.setText(L.tr("Prince of Persia"));
        over.setTextColor(GameTheme.TEXT_MUTED);
        over.setTextSize(12);
        over.setLetterSpacing(0.2f);
        over.setAllCaps(true);
        over.setGravity(Gravity.CENTER);
        panel.addView(over);
        TextView title = new TextView(mActivity);
        title.setText(GameTheme.TITLE);
        title.setTextColor(GameTheme.ACCENT_LIGHT);
        title.setTextSize(26);
        title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        panel.addView(title);
        View rule = new View(mActivity);
        rule.setBackgroundColor(GameTheme.ACCENT);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(dp(120), dp(2));
        rp.gravity = Gravity.CENTER_HORIZONTAL;
        rp.topMargin = dp(8);
        rp.bottomMargin = dp(12);
        panel.addView(rule, rp);

        for (Entry e : mEntries) {
            TextView t = new TextView(mActivity);
            e.view = t;
            t.setTextSize(18);
            t.setTypeface(Typeface.SERIF);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setPadding(dp(16), dp(8), dp(16), dp(8));
            t.setMinHeight(dp(50));   /* grows with the text: a long label in any language wraps instead of being cut */
            t.setMaxLines(4);
            t.setFocusable(true);
            t.setClickable(true);
            StateListDrawable bg = new StateListDrawable();
            bg.addState(new int[] { android.R.attr.state_focused }, box(GameTheme.FOCUS_FILL, GameTheme.FOCUS_EDGE, dp(2), dp(12)));
            bg.addState(new int[] { android.R.attr.state_pressed }, box(GameTheme.FOCUS_FILL, GameTheme.ACCENT, dp(2), dp(12)));
            bg.addState(new int[] {}, box(GameTheme.ROW, 0, 0, dp(12)));
            t.setBackground(bg);
            t.setOnClickListener(v -> choose(e));
            show(e);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            panel.addView(t, lp);
        }
        TextView hint = mHint = new TextView(mActivity);
        hint.setText(L.tr("D-pad: move    A: choose    B: close"));
        hint.setTextColor(GameTheme.TEXT_MUTED);
        hint.setTextSize(12);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(6), 0, 0);
        panel.addView(hint);
        setContentView(root);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!mEntries.isEmpty() && mEntries.get(0).view != null) mEntries.get(0).view.requestFocus();
    }

    private void show(Entry e) {
        e.view.setText(e.note == null ? e.label : e.label + " : " + e.note);
        e.view.setTextColor(GameTheme.TEXT);
    }

    private void choose(Entry e) {
        if (e.closes) dismiss();
        e.action.run();
        if (!e.closes && e.view != null) show(e);
    }

    void setHint(String text) { if (mHint != null) mHint.setText(text); }

    /* an entry's note changed (the language): redraw it */
    void setNote(int index, String note) {
        Entry e = mEntries.get(index);
        e.note = note;
        if (e.view != null) show(e);
    }

    private void move(int dir) {
        View f = getCurrentFocus();
        int i = 0;
        for (int k = 0; k < mEntries.size(); k++) if (mEntries.get(k).view == f) i = k;
        i = (i + dir + mEntries.size()) % mEntries.size();
        mEntries.get(i).view.requestFocus();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent ev) {
        int code = ev.getKeyCode();
        boolean up = ev.getAction() == KeyEvent.ACTION_UP;
        boolean down = ev.getAction() == KeyEvent.ACTION_DOWN;
        if (code == KeyEvent.KEYCODE_BUTTON_B || code == KeyEvent.KEYCODE_BACK) {
            if (up) dismiss();
            return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_DOWN) { if (down) move(1); return true; }
        if (code == KeyEvent.KEYCODE_DPAD_UP) { if (down) move(-1); return true; }
        if (code == KeyEvent.KEYCODE_BUTTON_SELECT || code == KeyEvent.KEYCODE_BUTTON_START) return true;   /* the chord's tail */
        return super.dispatchKeyEvent(ev);   /* A / Enter click the focused row */
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent ev) {
        if ((ev.getSource() & InputDevice.SOURCE_JOYSTICK) != 0 && ev.getAction() == MotionEvent.ACTION_MOVE) {
            float y = ev.getAxisValue(MotionEvent.AXIS_Y), hat = ev.getAxisValue(MotionEvent.AXIS_HAT_Y);
            if (Math.abs(hat) > 0.5f) { if (!mStickHeld) move(hat > 0 ? 1 : -1); mStickHeld = true; }
            else if (Math.abs(y) > 0.6f) { if (!mStickHeld) move(y > 0 ? 1 : -1); mStickHeld = true; }
            else if (Math.abs(y) < 0.3f) mStickHeld = false;
            return true;
        }
        return super.dispatchGenericMotionEvent(ev);
    }
}

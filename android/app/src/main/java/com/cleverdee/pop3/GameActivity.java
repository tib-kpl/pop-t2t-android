package com.cleverdee.pop3;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.widget.RelativeLayout;
import android.hardware.input.InputManager;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

import org.libsdl.app.SDLActivity;
import org.libsdl.app.SDLSurface;

/* SDL's activity, plus: our own surface (handed to wgpu, see GameSurface), the touch overlay on top
   (hidden while a physical controller is connected), and the screen kept on. Landscape is set in the
   manifest. The game itself lives in libpop3.so, entered through SDL_main. */
public class GameActivity extends SDLActivity implements InputManager.InputDeviceListener {
    private TouchOverlay mOverlay;
    private InputManager mInput;
    static boolean sRunning;
    private WifiManager.WifiLock mWifiLock;
    private MenuButton mMenuButton;
    private GameMenu mMenuDialog;
    private boolean mLeaving, mSelectDown, mStartDown, mChordLatched;
    private int mPadDevice = -1;
    private int mStickEvents;
    private final Handler mUi = new Handler(Looper.getMainLooper());
    private final Runnable mSync = this::syncMenuButton;

    @Override
    protected String[] getLibraries() {
        return new String[] { "SDL2", "pop3" };
    }

    @Override
    protected SDLSurface createSDLSurface(Context context) {
        return new GameSurface(context);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        /* a Java crash goes in the crash report too (the native side writes its own, host/window_android.c) */
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        final java.io.File crash = new java.io.File(GameStorage.root(this), "crash.txt");
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try (java.io.PrintWriter w = new java.io.PrintWriter(crash)) { e.printStackTrace(w); }
            catch (java.io.IOException io) { /* no report then */ }
            if (prev != null) prev.uncaughtException(t, e);
        });
        /* Resolution (MenuActivity): the lines the game renders, read by host/core.c and host/render_wgpu.c */
        try {
            int lines = getSharedPreferences("settings", MODE_PRIVATE).getInt("render_height", 540);
            android.system.Os.setenv("RC_RENDER_HEIGHT", Integer.toString(lines), true);
        } catch (android.system.ErrnoException e) { /* the default then */ }
        /* Game language (MenuActivity; Auto follows the phone): the Menu\<language> folder host/main.c and host/core.c use */
        try {
            String lang = GameStorage.gameLanguage(this);
            if (lang != null) android.system.Os.setenv("RC_LANGUAGE", lang, true);
        } catch (android.system.ErrnoException e) { /* the game's own choice then */ }
        /* the folder chosen in Game files (internal or SD card): host/window_android.c keeps the game, saves and logs there */
        try { android.system.Os.setenv("RC_DATA_DIR", GameStorage.root(this).getAbsolutePath(), true); }
        catch (android.system.ErrnoException e) { /* the internal folder then */ }
        super.onCreate(savedInstanceState);
        sRunning = true;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        /* use the whole screen, including the strip beside a camera cut-out */
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.layoutInDisplayCutoutMode = android.os.Build.VERSION.SDK_INT >= 30
            ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS   /* some MIUI/HyperOS phones kept a bar with SHORT_EDGES */
            : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        getWindow().setAttributes(lp);
        if (System.getenv("RC_NETPLAY") != null) {   /* keeps Wi-Fi out of power saving: fewer late inputs */
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            mWifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, "pop3");
            mWifiLock.acquire();
        }
        if (mLayout == null) return;   /* SDL showed an error (e.g. missing libraries) */
        mOverlay = new TouchOverlay(this);
        mLayout.addView(mOverlay, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                                                             ViewGroup.LayoutParams.MATCH_PARENT));
        mLayout.addView(mOverlay.knob(), new ViewGroup.LayoutParams(2, 2));   /* the stick knob, above the overlay */
        mOverlay.knob().setVisibility(View.GONE);
        /* a small, faint menu button (Resume, Back to launcher, Quit) while the touch controls are shown */
        mMenuButton = new MenuButton(this);
        int size = Math.round(getResources().getDisplayMetrics().density * 40);
        RelativeLayout.LayoutParams mp = new RelativeLayout.LayoutParams(size, size);
        mp.addRule(RelativeLayout.CENTER_HORIZONTAL);
        mp.topMargin = Math.round(getResources().getDisplayMetrics().density * 24);
        mLayout.addView(mMenuButton, mp);
        syncMenuButton();
        mInput = (InputManager) getSystemService(Context.INPUT_SERVICE);
        mInput.registerInputDeviceListener(this, null);
        updateOverlay();
    }

    /* the overlay saw the game's menu: it started fine */
    static void reachedMenu(Context c) { }

    /* host: audio keeps the game's sound clock running while paused, and is reopened on return */
    static native void nativeForeground(boolean foreground);

    @Override
    protected void onPause() {
        try { nativeForeground(false); } catch (UnsatisfiedLinkError e) { /* library failed to load */ }
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        try { nativeForeground(true); } catch (UnsatisfiedLinkError e) { /* library failed to load */ }
    }

    @Override
    protected void onDestroy() {
        mUi.removeCallbacksAndMessages(null);
        if (mMenuDialog != null) { mMenuDialog.dismiss(); mMenuDialog = null; }
        if (mInput != null) mInput.unregisterInputDeviceListener(this);
        if (mWifiLock != null && mWifiLock.isHeld()) mWifiLock.release();
        super.onDestroy();
        sRunning = false;
        /* the game is one run per process (SDL, the guest address space): leaving on purpose ends this process, which
           is the :game one, so the launcher (another process) stays */
        if (mLeaving) android.os.Process.killProcess(android.os.Process.myPid());
        /* a multiplayer session can't be left running: the next start is a clean process */
        if (System.getenv("RC_NETPLAY") != null) System.exit(0);
    }

    /* A real plugged-in or paired pad. Phones can list built-in parts as joysticks or gamepads, which must not
       hide the touch controls: only external devices with face buttons count. */
    private static boolean isController(InputDevice d) {
        if (d == null || d.isVirtual() || !d.isExternal()) return false;
        if ((d.getSources() & InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD) return false;
        boolean[] keys = d.hasKeys(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B);
        return keys[0] && keys[1];
    }

    /* host/window_android.c, for each joystick SDL finds: is the device of that name a real pad? Android knows which
       devices are external; SDL doesn't. A name Android doesn't list is trusted. */
    static boolean isRealController(String name) {
        boolean seen = false;
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice d = InputDevice.getDevice(id);
            if (d == null || !name.equals(d.getName())) continue;
            if (isController(d)) return true;
            seen = true;
        }
        if (seen) Log.i("pop3", "not a controller: " + name);
        return !seen;
    }

    private void updateOverlay() {
        boolean pad = false;
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice d = InputDevice.getDevice(id);
            if (isController(d)) { pad = true; Log.i("pop3", "controller: " + d.getName()); }
        }
        if (mOverlay != null) mOverlay.setControllerConnected(pad);
    }

    @Override public void onInputDeviceAdded(int id) { updateOverlay(); }
    @Override public void onInputDeviceRemoved(int id) { updateOverlay(); }
    @Override public void onInputDeviceChanged(int id) { updateOverlay(); }

    /* ------------------------------------------------------------------ input: hide the controls on pad use, menu */

    @Override
    public boolean dispatchKeyEvent(KeyEvent ev) {
        int code = ev.getKeyCode();
        boolean pad = KeyEvent.isGamepadButton(code)
            || ((ev.getSource() & (InputDevice.SOURCE_GAMEPAD | InputDevice.SOURCE_JOYSTICK)) != 0 && code != KeyEvent.KEYCODE_BACK);
        if (pad && ev.getAction() == KeyEvent.ACTION_DOWN && ev.getRepeatCount() == 0 && mOverlay != null) mOverlay.padActive(true);
        if (code == KeyEvent.KEYCODE_BUTTON_SELECT || code == KeyEvent.KEYCODE_BUTTON_START) {
            boolean down = ev.getAction() == KeyEvent.ACTION_DOWN;
            mPadDevice = ev.getDeviceId();
            if (code == KeyEvent.KEYCODE_BUTTON_SELECT) mSelectDown = down; else mStartDown = down;
            if (mChordLatched) {   /* the rest of the chord is the menu's, not the game's */
                if (!mSelectDown && !mStartDown) mChordLatched = false;
                return true;
            }
            if (mSelectDown && mStartDown) {   /* both down: open at once */
                mChordLatched = true;
                showGameMenu();
                return true;
            }
        }
        return super.dispatchKeyEvent(ev);
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent ev) {
        if (mOverlay != null && (ev.getSource() & (InputDevice.SOURCE_JOYSTICK | InputDevice.SOURCE_GAMEPAD)) != 0
                && ev.getAction() == MotionEvent.ACTION_MOVE) {
            float m = 0;
            for (int a : new int[] { MotionEvent.AXIS_X, MotionEvent.AXIS_Y, MotionEvent.AXIS_Z, MotionEvent.AXIS_RZ,
                                     MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_RTRIGGER })
                m = Math.max(m, Math.abs(ev.getAxisValue(a)));
            /* well past the dead zone, on three events in a row: stick drift doesn't count */
            if (m > 0.5f) { if (++mStickEvents >= 3) mOverlay.padActive(false); } else mStickEvents = 0;
        }
        return super.dispatchGenericMotionEvent(ev);
    }

    private void syncMenuButton() {
        if (mMenuButton != null && mOverlay != null)
            mMenuButton.setVisibility(mOverlay.controlsHidden() ? View.GONE : View.VISIBLE);
        mUi.removeCallbacks(mSync);
        mUi.postDelayed(mSync, 300);
    }

    /* called from the native SDL pad path (host/window_android.c) on the SDL thread */
    @SuppressWarnings("unused")
    void chordFromNative() { mUi.post(this::showGameMenu); }

    private String languageNote() {
        int c = GameStorage.languageChoice(this);
        if (c >= 0) return GameStorage.LANG_NAMES[c];
        String l = GameStorage.gameLanguage(this);
        for (int i = 0; l != null && i < GameStorage.LANGS.length; i++) if (GameStorage.LANGS[i].equals(l)) return L.tr("Auto") + " (" + GameStorage.LANG_NAMES[i] + ")";
        return L.tr("Auto");
    }

    private void showGameMenu() {
        if (mMenuDialog != null || isFinishing() || isDestroyed()) return;
        GameMenu m = new GameMenu(this);
        m.add("Resume", null, true, () -> { });
        final java.util.List<Integer> langs = GameStorage.installedLanguages(this);
        if (langs.size() > 1) {
            m.add("Language", languageNote(), false, () -> {
                int cur = GameStorage.languageChoice(this), next = -1;   /* Auto, then each installed one */
                if (cur < 0) next = langs.get(0);
                else for (int k = 0; k < langs.size(); k++) if (langs.get(k) == cur) { next = k + 1 < langs.size() ? langs.get(k + 1) : -1; break; }
                GameStorage.chooseLanguage(this, next);
                if (mMenuDialog != null) mMenuDialog.setNote(1, languageNote());
                if (mMenuDialog != null) mMenuDialog.setHint(L.tr("Takes effect at the next start"));
            });
        }
        m.add("Back to launcher", null, true, () -> {
            mLeaving = true;
            startActivity(new Intent(this, MenuActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finishAndRemoveTask();
        });
        m.add("Quit", null, true, () -> { mLeaving = true; finishAndRemoveTask(); });
        m.setOnDismissListener(d -> mMenuDialog = null);
        mMenuDialog = m;
        m.show();
        mSelectDown = mStartDown = false;
        /* the dialog takes the key-ups: tell SDL the chord's buttons are released, so the game doesn't see one held */
        if (mPadDevice >= 0) {
            try {
                org.libsdl.app.SDLControllerManager.onNativePadUp(mPadDevice, KeyEvent.KEYCODE_BUTTON_SELECT);
                org.libsdl.app.SDLControllerManager.onNativePadUp(mPadDevice, KeyEvent.KEYCODE_BUTTON_START);
            } catch (Throwable ignored) { /* no SDL yet */ }
        }
    }

    /* three faint bars in a circle, top centre: opens the game menu by touch */
    private final class MenuButton extends View {
        private final Paint mP = new Paint(Paint.ANTI_ALIAS_FLAG);
        MenuButton(Context c) {
            super(c);
            setOnClickListener(v -> showGameMenu());
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), r = Math.min(w, h) / 2f;
            mP.setStyle(Paint.Style.FILL);
            mP.setColor(0x55000000);
            c.drawCircle(w / 2, h / 2, r * 0.8f, mP);
            mP.setColor(0x99e8d9a8);
            for (int i = -1; i <= 1; i++) c.drawRoundRect(w / 2 - r * 0.35f, h / 2 + i * r * 0.28f - r * 0.05f,
                                                          w / 2 + r * 0.35f, h / 2 + i * r * 0.28f + r * 0.05f, r * 0.05f, r * 0.05f, mP);
        }
    }
}

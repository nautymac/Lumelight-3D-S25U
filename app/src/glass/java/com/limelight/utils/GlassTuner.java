package com.limelight.utils;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.Locale;



/**
 * 보면서 바로 맞추는 작은 조절 바: 위상, 추적 세기, 밝기, 대비.
 *
 * 평소에는 화면 오른쪽 위에 작은 "3D 조절" 버튼만 있고, 누르면 그 아래에 바가 열린다
 * (화면을 많이 가리지 않게 폭은 화면의 절반 남짓). 버튼과 바 밖의 터치는 그대로
 * 아래 화면으로 간다.
 *
 * 위상은 한 바퀴(0~1)를 도는 값이라 끝에서 넘어가면 반대쪽에서 이어진다. −/+ 는 한 칸씩,
 * 누르고 있으면 계속 움직인다. 추적 세기는 이 필름에서 맞다고 확인한 1.5~2.5 안에서만.
 *
 * 밝기·대비가 있는 이유: 필름 3D 는 각 눈에 자기 몫의 화소만 가고 두 그림 사이에 어두운
 * 틈이 있어서 2D 보다 눈에 띄게 어둡다. 화면 밝기는 이미 최대라, 그림 쪽을 올린다.
 */
final class GlassTuner extends FrameLayout {

    interface Listener {
        /** 값이 바뀔 때마다. 저장과 다시 그리기는 받는 쪽이 한다. */
        void onTune(float phase, float gap, float boost, float contrast);
    }

    /** 밝기: 1 = 그대로, 클수록 어두운 쪽·중간을 끌어올림 (흰색은 흰색 그대로). */
    static final float MIN_BOOST = 1f;
    static final float MAX_BOOST = 2f;
    /** 대비: 1 = 그대로, 클수록 밝은 곳은 더 밝게, 어두운 곳은 더 어둡게. */
    static final float MIN_CONTRAST = 0.8f;
    static final float MAX_CONTRAST = 1.6f;

    private static final int SEEK_MAX = 1000;
    private static final int PHASE = 0;
    private static final int GAP = 1;
    private static final int BOOST = 2;
    private static final int CONTRAST = 3;
    private final String[] names;
    private static final float[] STEPS = {0.01f, 0.01f, 0.02f, 0.02f};

    private final Listener listener;
    private final float[] min;
    private final float[] max;
    private final float[] value = new float[4];
    /**
     * The phase goes round (1 = 0). The phase slider spans half a turn each way of the value the
     * bar opened with, and the shown number does not jump back at 0.99 → 1 (user, 2026-12-08:
     * "0.99에서 1로 되면 다시 처음으로 가버려서 문제다"). phaseRaw is that unwrapped number;
     * value[PHASE] (what is used and saved) is it taken round into 0..1.
     */
    private float phaseRaw;
    private final TextView[] text = new TextView[4];
    private final SeekBar[] seek = new SeekBar[4];
    private final Handler repeat = new Handler(Looper.getMainLooper());

    private final Button toggle;
    private LinearLayout panel;     // 버튼의 람다가 읽으므로 final 이 아니다
    /** The phase row (3D 조절) and the 밝기·대비 rows (밝기); one of them shows at a time. */
    private LinearLayout phaseBox;
    private LinearLayout extra;
    private Button more;
    private static final int CLOSED = 0;
    private static final int PHASE_MODE = 1;
    private static final int BRIGHT_MODE = 2;
    private int mode = CLOSED;
    private boolean syncing;

    /**
     * The bar closes by itself: this long after the finger lifts once something was changed,
     * and after IDLE_CLOSE_MS when it was only opened or touched without a change
     * (as in DepthFlix; a bar left open sits over the game).
     */
    private static final long AUTO_CLOSE_MS = 1500;
    private static final long IDLE_CLOSE_MS = 5000;
    private final Runnable autoClose = () -> open(CLOSED);
    /** A finger is down on the bar or its button: never close under it. */
    private boolean touching;
    /** Something was changed since the bar opened. */
    private boolean changed;

    GlassTuner(Context c, float phase, float gap, float boost, float contrast,
               float minGap, float maxGap, Listener listener) {
        super(c);
        this.listener = listener;
        names = new String[]{c.getString(com.limelight.R.string.glass_tune_phase), c.getString(com.limelight.R.string.glass_tune_track),
                c.getString(com.limelight.R.string.glass_tune_bright), c.getString(com.limelight.R.string.glass_tune_contrast)};
        min = new float[]{0f, minGap, MIN_BOOST, MIN_CONTRAST};
        max = new float[]{1f, maxGap, MAX_BOOST, MAX_CONTRAST};

        toggle = new Button(c);
        toggle.setText(com.limelight.R.string.glass_tune);
        toggle.setAllCaps(false);
        toggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        toggle.setTextColor(Color.WHITE);
        toggle.setMinWidth(0);
        toggle.setMinHeight(0);
        toggle.setMinimumWidth(0);
        toggle.setMinimumHeight(0);
        toggle.setPadding(dp(10), dp(4), dp(10), dp(4));
        toggle.setBackground(round(0x99202020));
        toggle.setOnClickListener(v -> open(mode == PHASE_MODE ? CLOSED : PHASE_MODE));
        LayoutParams tl = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30),
                Gravity.TOP | Gravity.END);
        tl.setMargins(0, dp(8), dp(8), 0);
        // 자동 (v20.2.8): shows or hides 자동 기울기 켬/끔, left of 3D 조절.
        final android.content.SharedPreferences tp = c.getSharedPreferences("glass_tilt", Context.MODE_PRIVATE);
        final Button auto = smallButton(c);
        final Runnable showAuto = () -> {
            boolean on = GlassLens.autoTilt;
            auto.setText(on ? com.limelight.R.string.glass_auto_tilt_on : com.limelight.R.string.glass_auto_tilt_off);
            auto.setBackground(round(on ? 0x991E6FD9 : 0x99202020));
        };
        showAuto.run();
        auto.setOnClickListener(v -> {
            GlassLens.autoTilt = !GlassLens.autoTilt;
            tp.edit().putBoolean("auto_tilt", GlassLens.autoTilt).apply();
            showAuto.run();
        });
        final Button fold = smallButton(c);
        fold.setBackground(round(0x99202020));
        final Runnable showFold = () -> {
            boolean open = tp.getBoolean("auto_menu", false);
            fold.setText(open ? com.limelight.R.string.glass_auto_menu_open : com.limelight.R.string.glass_auto_menu_closed);
            auto.setVisibility(open ? VISIBLE : GONE);
        };
        showFold.run();
        fold.setOnClickListener(v -> {
            tp.edit().putBoolean("auto_menu", !tp.getBoolean("auto_menu", false)).apply();
            showFold.run();
        });
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30));
        al.rightMargin = dp(8);
        bar.addView(auto, al);
        LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30));
        fl.rightMargin = dp(8);
        bar.addView(fold, fl);
        // 밝기: opens the bar with brightness and contrast only (user, 2026-12-07, as in
        // DepthFlix); 3D 조절 opens the phase alone. Either button closes what it opened.
        more = new Button(c);
        more.setAllCaps(false);
        more.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        more.setTextColor(Color.WHITE);
        more.setMinWidth(0);
        more.setMinHeight(0);
        more.setMinimumWidth(0);
        more.setMinimumHeight(0);
        more.setPadding(dp(10), dp(4), dp(10), dp(4));
        more.setBackground(round(0x99202020));
        more.setOnClickListener(v -> open(mode == BRIGHT_MODE ? CLOSED : BRIGHT_MODE));
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30));
        ml.rightMargin = dp(8);
        bar.addView(more, ml);
        bar.addView(toggle, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30)));
        addView(bar, tl);

        panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(8), dp(4), dp(8), dp(4));
        panel.setBackground(round(0xCC202020));
        panel.setClickable(true);   // 바 위의 터치가 아래 화면으로 새지 않게
        for (int i : new int[]{PHASE, GAP, BOOST, CONTRAST}) {
            text[i] = label();
            seek[i] = seekBar(i);
        }
        // 3D 조절 shows the phase; 밝기 shows brightness and contrast (user, 2026-12-07, as in
        // DepthFlix). 추적 is not shown: eye-position following is off (since v20.2.8), so
        // it changed nothing. Its value is still carried through onTune, so the saved gap stays.
        phaseBox = new LinearLayout(c);
        phaseBox.setOrientation(LinearLayout.VERTICAL);
        phaseBox.addView(row(PHASE));
        panel.addView(phaseBox);
        extra = new LinearLayout(c);
        extra.setOrientation(LinearLayout.VERTICAL);
        extra.addView(row(BOOST));
        extra.addView(row(CONTRAST));
        panel.addView(extra);

        LayoutParams pl = new LayoutParams(dp(360), ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        pl.setMargins(0, dp(42), dp(8), 0);
        addView(panel, pl);
        open(CLOSED);

        setValues(phase, gap, boost, contrast);
    }

    /** 다른 곳(도구 등)에서 값이 바뀌었을 때 표시를 맞춘다. */
    void setValues(float phase, float gap, float boost, float contrast) {
        value[PHASE] = wrap(phase);
        // Open: the same phase, nearest to where the slider is; closed: centre it there.
        if (mode == PHASE_MODE) phaseRaw = nearest(value[PHASE], phaseRaw);
        else centrePhase();
        value[GAP] = clamp(GAP, gap);
        value[BOOST] = clamp(BOOST, boost);
        value[CONTRAST] = clamp(CONTRAST, contrast);
        sync();
    }

    private Button smallButton(Context c) {
        Button b = new Button(c);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        b.setTextColor(Color.WHITE);
        b.setMinWidth(0);
        b.setMinHeight(0);
        b.setMinimumWidth(0);
        b.setMinimumHeight(0);
        b.setPadding(dp(10), dp(4), dp(10), dp(4));
        return b;
    }

    /** Opens the phase (3D 조절) or closes the bar; kept for callers outside. */
    void setOpen(boolean open) {
        open(open ? PHASE_MODE : CLOSED);
    }

    private void open(int m) {
        removeCallbacks(autoClose);
        changed = false;
        mode = m;
        if (m == PHASE_MODE) { centrePhase(); sync(); }
        panel.setVisibility(m == CLOSED ? GONE : VISIBLE);
        phaseBox.setVisibility(m == PHASE_MODE ? VISIBLE : GONE);
        extra.setVisibility(m == BRIGHT_MODE ? VISIBLE : GONE);
        toggle.setText(m == PHASE_MODE ? com.limelight.R.string.glass_tune_close : com.limelight.R.string.glass_tune);
        more.setText(m == BRIGHT_MODE ? com.limelight.R.string.glass_tune_close : com.limelight.R.string.glass_tune_bright);
        if (m != CLOSED) postDelayed(autoClose, IDLE_CLOSE_MS);
    }

    private void armAutoClose() {
        removeCallbacks(autoClose);
        if (panel.getVisibility() == VISIBLE) {
            postDelayed(autoClose, changed ? AUTO_CLOSE_MS : IDLE_CLOSE_MS);
        }
    }

    /**
     * Watches every touch that lands on the bar or its button, to hold the bar open while a
     * finger is on it and to time its closing from the moment the finger lifts.
     */
    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        boolean handled = super.dispatchTouchEvent(e);
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            if (handled) {
                touching = true;
                removeCallbacks(autoClose);
            }
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            if (touching) {
                touching = false;
                armAutoClose();
            }
        }
        return handled;
    }

    private void set(int which, float v) {
        if (which == PHASE) {
            phaseRaw = v;
            if (v < min[PHASE] || v > max[PHASE]) {   // − / + past an end: move the window along
                min[PHASE] = v - 0.5f;
                max[PHASE] = v + 0.5f;
            }
        }
        value[which] = which == PHASE ? wrap(v) : clamp(which, v);
        sync();
        changed = true;
        if (!touching) armAutoClose();
        listener.onTune(value[PHASE], value[GAP], value[BOOST], value[CONTRAST]);
    }

    private void sync() {
        syncing = true;
        for (int i = 0; i < 4; i++) {
            float shown = i == PHASE ? phaseRaw : value[i];
            text[i].setText(String.format(Locale.US, "%s %.2f", names[i], shown));
            seek[i].setProgress(Math.round((shown - min[i]) / (max[i] - min[i]) * SEEK_MAX));
        }
        syncing = false;
    }

    private LinearLayout row(int which) {
        LinearLayout r = new LinearLayout(getContext());
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        // 88 dp: "Contrast 1.15" wrapped onto two lines at 64 dp.
        r.addView(text[which], new LinearLayout.LayoutParams(dp(88), ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(stepButton("−", which, -1), new LinearLayout.LayoutParams(dp(34), dp(30)));
        r.addView(seek[which], new LinearLayout.LayoutParams(0, dp(30), 1f));
        r.addView(stepButton("+", which, +1), new LinearLayout.LayoutParams(dp(34), dp(30)));
        return r;
    }

    /** 한 번 누르면 한 칸, 누르고 있으면 계속. */
    @SuppressLint("ClickableViewAccessibility")
    private Button stepButton(String label, final int which, final int sign) {
        Button b = new Button(getContext());
        b.setText(label);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setTextColor(Color.WHITE);
        b.setMinWidth(0);
        b.setMinHeight(0);
        b.setMinimumWidth(0);
        b.setMinimumHeight(0);
        b.setPadding(0, 0, 0, 0);
        b.setBackground(round(0x66FFFFFF));
        final Runnable[] tick = new Runnable[1];
        tick[0] = () -> {
            set(which, (which == PHASE ? phaseRaw : value[which]) + sign * STEPS[which]);
            repeat.postDelayed(tick[0], 80);
        };
        b.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    set(which, (which == PHASE ? phaseRaw : value[which]) + sign * STEPS[which]);
                    repeat.postDelayed(tick[0], 400);
                    v.setPressed(true);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    repeat.removeCallbacks(tick[0]);
                    v.setPressed(false);
                    return true;
                default:
                    return true;
            }
        });
        return b;
    }

    private TextView label() {
        TextView t = new TextView(getContext());
        t.setTextColor(Color.WHITE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        return t;
    }

    private SeekBar seekBar(final int which) {
        SeekBar s = new SeekBar(getContext());
        s.setMax(SEEK_MAX);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean user) {
                if (user && !syncing) {
                    set(which, min[which] + (max[which] - min[which]) * p / SEEK_MAX);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { }
            @Override public void onStopTrackingTouch(SeekBar sb) { }
        });
        return s;
    }

    private GradientDrawable round(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(8));
        return d;
    }

    private float clamp(int which, float v) {
        return Math.max(min[which], Math.min(max[which], v));
    }

    /** The slider window: half a turn each way of the phase now. */
    private void centrePhase() {
        phaseRaw = value[PHASE];
        min[PHASE] = phaseRaw - 0.5f;
        max[PHASE] = phaseRaw + 0.5f;
    }

    /** The number equal to phase (mod 1) that is nearest to near. */
    private static float nearest(float phase, float near) {
        return phase + Math.round(near - phase);
    }

    private static float wrap(float p) {
        float w = p % 1f;
        return w < 0 ? w + 1f : w;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDetachedFromWindow() {
        repeat.removeCallbacksAndMessages(null);
        removeCallbacks(autoClose);
        super.onDetachedFromWindow();
    }

    /** 바와 버튼 밖의 빈 곳은 터치를 가져가지 않는다. */
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        return false;
    }

    @Override
    public void setVisibility(int visibility) {
        if (visibility != VISIBLE) {
            repeat.removeCallbacksAndMessages(null);
        }
        super.setVisibility(visibility);
    }
}

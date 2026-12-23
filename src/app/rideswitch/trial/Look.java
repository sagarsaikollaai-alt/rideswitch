package app.rideswitch.trial;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;

/** The look: plum, lilac, champagne and pearl, big rounded shapes and one typeface. */
abstract class Look extends Activity {
    static final int INK = 0xFF1D1529, PLUM = 0xFF2B1F3E, LILAC = 0xFFCDC2F5, GOLD = 0xFFE8C993, PEARL = 0xFFF4F2F7, WHITE = Color.WHITE, QUIET = 0xFF665E75, GLASS = 0x1AFFFFFF, FROST = 0x66FFFFFF, MAUVE = 0xFF6A5A86;
    private Typeface plain, strong;

    int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    Typeface face(boolean bold) {
        if (plain == null) { plain = cut(400); strong = cut(500); }
        return bold ? strong : plain;
    }
    private Typeface cut(int w) { Typeface t = new Typeface.Builder(getAssets(), "outfit.ttf").setFontVariationSettings("'wght' " + w).build(); return t != null ? t : Typeface.DEFAULT; }

    // ---- Boxes

    LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setClipChildren(false); l.setClipToPadding(false); return l; }
    LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); l.setBaselineAligned(false); return l; }
    LinearLayout card(int color, float radius, int padX, int padY) { LinearLayout l = column(); l.setPadding(dp(padX), dp(padY), dp(padX), dp(padY)); l.setBackground(shape(color, radius)); return l; }
    static Drawable flat(int color, float radius) { GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(radius); return g; }
    Drawable shape(int color, float radius) { return flat(color, dp(radius)); }
    Drawable pressable(int color, float radius) { return new RippleDrawable(ColorStateList.valueOf(Color.luminance(color) < 0.2f ? 0x40FFFFFF : 0x22000000), shape(color, radius), shape(WHITE, radius)); }
    LinearLayout.LayoutParams at(int w, int h, float weight, int left, int top) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w > 0 ? dp(w) : w, h > 0 ? dp(h) : h, weight); p.leftMargin = dp(left); p.topMargin = dp(top); return p; }
    LinearLayout.LayoutParams under(int top) { return at(-1, -2, 0, 0, top); }
    FrameLayout.LayoutParams in(int w, int h, int gravity) { return new FrameLayout.LayoutParams(w > 0 ? dp(w) : w, h > 0 ? dp(h) : h, gravity); }
    View space(LinearLayout l) { View v = new View(this); l.addView(v, at(1, 0, 1, 0, 0)); return v; }
    /** A screen that fills the phone, and scrolls when the phone is small or the text is large. */
    LinearLayout scrolling(ViewGroup parent, int padBottom) {
        ScrollView s = new ScrollView(this); s.setFillViewport(true); s.setClipChildren(false); s.setVerticalScrollBarEnabled(false);
        LinearLayout l = column(); l.setPadding(dp(20), dp(14), dp(20), dp(padBottom)); s.addView(l, new FrameLayout.LayoutParams(-1, -2)); parent.addView(s, new ViewGroup.LayoutParams(-1, -1)); return l;
    }

    // ---- Things in boxes

    TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setTypeface(face(bold));
        if (size >= 28) { t.setLetterSpacing(-0.02f); t.setLineSpacing(0, 0.86f); } return t;
    }
    TextView heading(String s, float size, int color) { TextView t = text(s, size, color, true); if (android.os.Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true); return t; }
    TextView pill(String s, int color) { TextView t = text(s, 14, INK, false); t.setPadding(dp(13), dp(6), dp(13), dp(6)); t.setBackground(shape(color, 18)); return t; }
    ImageView icon(int id, int color, int size) { ImageView v = new ImageView(this); v.setImageResource(id); v.setColorFilter(color); int p = dp(Math.max(0, (size - 23) / 2f)); v.setPadding(p, p, p, p); return v; }
    ImageView badge(int id, int back, int front, int size) { ImageView v = icon(id, front, size); v.setBackground(shape(back, size / 2f)); return v; }
    ImageView round(int id, String label, int back, int front, Runnable r) { ImageView v = badge(id, back, front, 48); v.setBackground(pressable(back, 24)); v.setContentDescription(label); return tap(v, r); }
    /** The tuk-tuk. It floats gently when asked, unless the phone has animations turned off. */
    ImageView auto(boolean floats) {
        ImageView v = new ImageView(this); v.setImageResource(R.drawable.auto); v.setScaleType(ImageView.ScaleType.FIT_CENTER); v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (floats && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            final android.animation.ObjectAnimator a = android.animation.ObjectAnimator.ofFloat(v, "translationY", 0, -dp(5)); a.setDuration(1300); a.setRepeatCount(-1); a.setRepeatMode(android.animation.ValueAnimator.REVERSE);
            v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() { public void onViewAttachedToWindow(View x) { a.start(); } public void onViewDetachedFromWindow(View x) { a.cancel(); } });
        }
        return v;
    }
    /** The big pill button with a round icon at its end. */
    LinearLayout action(String s, int icon, int back, int front, Runnable r) {
        LinearLayout l = row(); l.setPadding(dp(24), dp(8), dp(8), dp(8)); l.setMinimumHeight(dp(62)); l.setBackground(pressable(back, 31));
        TextView t = text(s, 18, front, true); l.addView(t, at(0, -2, 1, 0, 0)); l.addView(badge(icon, front, back, 46), at(46, 46, 0, 8, 0)); l.setTag(t); role(l); return tap(l, r);
    }
    TextView small(String s, int back, int front, Runnable r) { TextView t = text(s, 16, front, true); t.setGravity(Gravity.CENTER); t.setMinHeight(dp(52)); t.setPadding(dp(10), dp(6), dp(10), dp(6)); t.setBackground(pressable(back, 26)); role(t); return tap(t, r); }
    static void role(View v) { v.setAccessibilityDelegate(new View.AccessibilityDelegate() { @Override public void onInitializeAccessibilityNodeInfo(View h, android.view.accessibility.AccessibilityNodeInfo i) { super.onInitializeAccessibilityNodeInfo(h, i); i.setClassName("android.widget.Button"); } }); }
    static <T extends View> T tap(T v, final Runnable r) { v.setFocusable(true); v.setOnClickListener(new View.OnClickListener() { public void onClick(View x) { r.run(); } }); return v; }
    LinearLayout field(String label, int dot, float dotRadius, EditText e) {
        LinearLayout l = row(); l.setMinimumHeight(dp(62)); View d = new View(this); d.setBackground(shape(dot, dotRadius)); l.addView(d, at(14, 14, 0, 0, 0));
        LinearLayout c = column(); TextView t = text(label, 13, QUIET, false); e.setId(View.generateViewId()); t.setLabelFor(e.getId()); c.addView(t); c.addView(e, under(0)); l.addView(c, at(0, -2, 1, 14, 0)); return l;
    }
    EditText entry(String hint) {
        EditText e = new EditText(this); e.setHint(hint); e.setHintTextColor(QUIET); e.setTextColor(INK); e.setTextSize(17); e.setTypeface(face(true)); e.setSingleLine(); e.setBackground(null); e.setPadding(0, dp(1), 0, dp(6));
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS); e.setTypeface(face(true)); return e;
    }
    LinearLayout head(View left, String a, String b, View right, int color) {
        LinearLayout l = row(); l.addView(left, at(48, 48, 0, 0, 0)); LinearLayout c = column(); TextView x = text(a, 17, color, true), y = text(b, 14, color, false);
        for (TextView t : new TextView[]{x, y}) { t.setGravity(Gravity.CENTER); t.setMaxLines(1); t.setEllipsize(android.text.TextUtils.TruncateAt.END); c.addView(t, under(0)); }
        l.addView(c, at(0, -2, 1, 8, 0)); l.addView(right, at(48, 48, 0, 8, 0)); l.setTag(x); return l;
    }

    // ---- The sheet that replaces Android's grey pop-ups

    interface Pick { void at(int i); }
    /** strong: which choice is the main one, or -1 for a plain list. dismissed may be null. */
    Dialog sheet(String title, String body, String[] choices, int strong, final Pick pick, final Runnable dismissed) {
        final Dialog d = new Dialog(this, R.style.Sheet); ScrollView s = new ScrollView(this); LinearLayout l = card(PEARL, 34, 20, 26); s.addView(l); FrameLayout out = new FrameLayout(this); out.setPadding(dp(10), 0, dp(10), dp(10)); out.addView(s);
        TextView h = heading(title, 25, INK); l.addView(h, at(-1, -2, 0, 4, 0)); if (body != null) { TextView t = text(body, 16, INK, false); t.setLineSpacing(0, 1.12f); t.setTextIsSelectable(false); l.addView(t, at(-1, -2, 0, 4, 10)); }
        for (int i = 0; i < choices.length; i++) {
            final int n = i; Runnable r = new Runnable() { public void run() { d.dismiss(); if (pick != null) pick.at(n); } };
            TextView t = small(choices[i], i == strong ? INK : WHITE, i == strong ? WHITE : INK, r); t.setTag("choice" + i); t.setMinHeight(dp(58));
            if (strong < 0) { t.setGravity(Gravity.CENTER_VERTICAL); t.setPadding(dp(22), dp(10), dp(22), dp(10)); } l.addView(t, under(i == 0 ? 20 : 8));
        }
        d.setContentView(out); d.setTitle(title); if (dismissed != null) d.setOnCancelListener(new DialogInterface.OnCancelListener() { public void onCancel(DialogInterface x) { dismissed.run(); } });
        Window w = d.getWindow(); w.setGravity(Gravity.BOTTOM); w.setLayout(-1, -2); w.setDimAmount(0.55f); d.show(); return d;
    }
}

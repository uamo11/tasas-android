package com.tasas.ve;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.method.DigitsKeyListener;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.tasas.ve.core.RateFormatter;

/** Paleta AMOLED y fábricas de vistas/drawables (sin XML de layouts, sin AndroidX). */
final class Ui {
    static final int BG = 0xFF000000;
    static final int CARD = 0xFF101010;
    static final int BORDER = 0xFF222222;
    static final int SURFACE = 0xFF1C1C1E;
    static final int TEXT = 0xFFFFFFFF;
    static final int TEXT2 = 0xFF8E8E93;
    static final int YELLOW = 0xFFF3BA2F;
    static final int GREEN = 0xFF34C759;
    static final int RED = 0xFFFF3B30;

    static final int[] ACCENT = {0xFF007AFF, 0xFFF3BA2F, 0xFF0A58CA, 0xFF34C759};
    static final String[] NAMES = {"BCV", "Binance P2P", "Euro", "Manual"};
    static final String[] TAB_NAMES = {"BCV", "Binance", "Euro", "Manual"};
    static final String[] SYMBOLS = {"USD", "USDT", "EUR", "USD"};
    static final int[] ICONS = {R.drawable.ic_bcv, R.drawable.ic_binance, R.drawable.ic_euro, R.drawable.ic_manual};
    /** Tamaño del logo dentro del círculo de 40dp; los logos circulares lo ocupan entero. */
    static final int[] ICON_DP = {40, 24, 40, 30};
    static final boolean[] ICON_BG = {false, true, false, true};

    static final int ICON_MUTED = 0xFF555555;
    static final int CHIP_BG = 0xFF0C0C0C;
    static final int CHIP_BORDER = 0xFF1A1A1A;

    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static final Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);

    final Context ctx;
    private final float density;

    Ui(Context ctx) {
        this.ctx = ctx;
        this.density = ctx.getResources().getDisplayMetrics().density;
    }

    int dp(float v) {
        return Math.round(v * density);
    }

    static int alpha(int color, int a) {
        return (color & 0x00FFFFFF) | (a << 24);
    }

    GradientDrawable rounded(int color, float radiusDp, int stroke, float strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) d.setStroke(Math.max(1, dp(strokeDp)), stroke);
        return d;
    }

    GradientDrawable oval(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    Drawable card() {
        return rounded(CARD, 16, BORDER, 1);
    }

    /** Ripple acotado a la forma del contenido. */
    Drawable ripple(Drawable content, float radiusDp) {
        return new RippleDrawable(ColorStateList.valueOf(0x22FFFFFF), content, rounded(0xFFFFFFFF, radiusDp, 0, 0));
    }

    /** Brillo radial sutil desde el centro superior. */
    GradientDrawable glow(int accent, float radiusDp, float cornerDp, int alpha) {
        GradientDrawable g = new GradientDrawable();
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setGradientCenter(0.5f, 0f);
        g.setGradientRadius(dp(radiusDp));
        g.setColors(new int[] {alpha(accent, alpha), 0x00000000});
        g.setCornerRadius(dp(cornerDp));
        return g;
    }

    Drawable glowCard(int accent) {
        LayerDrawable l = new LayerDrawable(new Drawable[] {card(), glow(accent, 240, 16, 0x38)});
        int inset = Math.max(1, dp(1));
        l.setLayerInset(1, inset, inset, inset, inset);
        return l;
    }

    TextView text(String s, float sp, int color, Typeface tf) {
        TextView t = new TextView(ctx);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(tf);
        t.setIncludeFontPadding(false);
        return t;
    }

    TextView money(float sp) {
        TextView t = text("", sp, TEXT, BOLD);
        t.setFontFeatureSettings("tnum");
        t.setSingleLine(true);
        return t;
    }

    TextView badge(String s) {
        TextView b = text(s, 10, TEXT2, BOLD);
        b.setLetterSpacing(0.08f);
        b.setPadding(dp(7), dp(3), dp(7), dp(3));
        b.setBackground(rounded(SURFACE, 6, 0, 0));
        b.setGravity(Gravity.CENTER);
        return b;
    }

    /** Badge de moneda con el color de acento de su tarjeta sobre un fondo translúcido. */
    void accentBadge(TextView b, int accent) {
        b.setTextColor(accent);
        b.setBackground(rounded(alpha(accent, 0x1F), 6, 0, 0));
    }

    /** Ícono vectorial teñido. */
    ImageView icon(int res, int tint) {
        ImageView v = new ImageView(ctx);
        v.setImageResource(res);
        v.setImageTintList(ColorStateList.valueOf(tint));
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return v;
    }

    EditText amountInput(float sp, boolean bold) {
        EditText e = new EditText(ctx);
        e.setBackground(null);
        e.setPadding(0, 0, 0, 0);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        e.setTextColor(TEXT);
        e.setHintTextColor(0xFF3A3A3C);
        e.setHint("0");
        e.setTypeface(bold ? BOLD : MEDIUM);
        e.setFontFeatureSettings("tnum");
        e.setSingleLine(true);
        e.setIncludeFontPadding(false);
        e.setKeyListener(DigitsKeyListener.getInstance("0123456789.,"));
        // Mantiene el teclado numérico aunque el KeyListener acepte la coma.
        e.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(14)});
        return e;
    }

    /** Píldora/chip con ripple. */
    TextView pill(String s, float sp, float radiusDp, int bg, int border) {
        TextView t = text(s, sp, TEXT, MEDIUM);
        t.setGravity(Gravity.CENTER);
        t.setBackground(ripple(rounded(bg, radiusDp, border, 1), radiusDp));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    /** Botón píldora compacto con solo ícono. */
    ImageView iconPill(int res, String description) {
        ImageView b = icon(res, TEXT);
        b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        b.setPadding(dp(13), dp(7), dp(13), dp(7));
        b.setBackground(ripple(rounded(SURFACE, 999, BORDER, 1), 999));
        b.setClickable(true);
        b.setFocusable(true);
        b.setContentDescription(description);
        return b;
    }

    /** Botón circular de intercambio con "anillo" negro para recortarse sobre las tarjetas. */
    TextView swapButton() {
        TextView b = text("↑↓", 17, TEXT, BOLD);
        b.setGravity(Gravity.CENTER);
        GradientDrawable bg = oval(SURFACE);
        bg.setStroke(dp(4), BG);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), bg, oval(0xFFFFFFFF)));
        b.setClickable(true);
        b.setFocusable(true);
        b.setElevation(dp(6));
        b.setContentDescription("Intercambiar");
        return b;
    }

    /** "4.703,85" con los decimales más pequeños y tenues. */
    static CharSequence amount(String formatted) {
        SpannableString s = new SpannableString(formatted);
        int i = RateFormatter.decimalStart(formatted);
        if (i >= 0) {
            s.setSpan(new RelativeSizeSpan(0.7f), i, formatted.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new ForegroundColorSpan(0x99FFFFFF), i, formatted.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return s;
    }

    static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, w);
    }

    LinearLayout vertical() {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout row() {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    View space() {
        return new View(ctx);
    }
}

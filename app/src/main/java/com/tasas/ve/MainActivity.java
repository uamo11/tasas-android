package com.tasas.ve;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.tasas.ve.core.RateCalculator;
import com.tasas.ve.core.RateFormatter;
import com.tasas.ve.core.RateParser;
import com.tasas.ve.core.RateRepository;
import com.tasas.ve.core.Rates;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public final class MainActivity extends Activity {
    private static final int MODE_LIST = 0, MODE_TABS = 1;
    private static final long AUTO_REFRESH_MS = 10 * 60_000L;
    private static final long AGE_TICK_MS = 30_000L;
    private static final long COPIED_MS = 1200L;
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Handler main = new Handler(Looper.getMainLooper());
    private Ui ui;
    private RateRepository repo;
    private Rates rates;
    private ExecutorService pool;
    private boolean fetching;
    private long lastAttempt;
    private int mode;

    // Header
    private ImageView modeButton;
    private TextView ageText;
    private View statusDot;
    private GradientDrawable statusDrawable;
    private ObjectAnimator pulse;
    private FrameLayout body;

    // Modo Lista
    private ScrollView listView;
    private boolean listToBs = true;
    private float listRotation;
    private EditText listInput, manualListInput;
    private TextView listBadge;
    private final TextView[] cardRate = new TextView[Rates.COUNT];
    private final TextView[] cardResult = new TextView[Rates.COUNT];
    private final TextView[] cardBadge = new TextView[Rates.COUNT];
    private final ImageView[] cardCopy = new ImageView[Rates.COUNT];
    private final double[] cardValue = new double[Rates.COUNT];
    private final Runnable[] copyReset = new Runnable[Rates.COUNT];

    // Modo Pestañas (se construye de forma diferida)
    private ScrollView tabsView;
    private int tab;
    private boolean tabsTopForeign = true;
    private boolean lastEditedTop = true;
    private boolean syncing;
    private float tabsRotation;
    private final TextView[] tabViews = new TextView[Rates.COUNT];
    private View manualTabCard, featuredCard;
    private EditText manualTabInput, topInput, bottomInput;
    private TextView featuredLabel, featuredValue, featuredSub, topBadge, bottomBadge;

    private final Runnable ageTicker = new Runnable() {
        @Override
        public void run() {
            updateAge();
            main.postDelayed(this, AGE_TICK_MS);
        }
    };

    // ------------------------------------------------------------------ ciclo de vida

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ui = new Ui(this);
        repo = new RateRepository(new PrefsStore(getSharedPreferences("tasas", MODE_PRIVATE)));
        rates = repo.load(); // caché instantánea (o valores por defecto)
        mode = repo.loadMode();
        tab = repo.loadTab();

        setupWindow();
        setContentView(buildRoot());
        showMode(mode, false);
        renderRates();
        updateAge();

        pool = Executors.newFixedThreadPool(2);
        refresh(false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        main.removeCallbacks(ageTicker);
        main.postDelayed(ageTicker, AGE_TICK_MS);
        updateAge();
        long now = System.currentTimeMillis();
        if (!fetching && now - rates.updatedAt > AUTO_REFRESH_MS && now - lastAttempt > 60_000L) {
            refresh(false);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        main.removeCallbacks(ageTicker);
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacksAndMessages(null);
        if (pulse != null) pulse.cancel();
        if (pool != null) pool.shutdownNow();
        super.onDestroy();
    }

    // ------------------------------------------------------------------ ventana edge-to-edge

    @SuppressWarnings("deprecation")
    private void setupWindow() {
        Window w = getWindow();
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 29) {
            w.setNavigationBarContrastEnforced(false);
            w.setStatusBarContrastEnforced(false);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
        } else {
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    @SuppressWarnings("deprecation")
    private static WindowInsets applyInsets(View v, WindowInsets insets) {
        int l, t, r, b;
        if (Build.VERSION.SDK_INT >= 30) {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsets.Type.ime());
            l = bars.left;
            t = bars.top;
            r = bars.right;
            b = Math.max(bars.bottom, ime.bottom);
        } else {
            l = insets.getSystemWindowInsetLeft();
            t = insets.getSystemWindowInsetTop();
            r = insets.getSystemWindowInsetRight();
            b = insets.getSystemWindowInsetBottom();
        }
        v.setPadding(l, t, r, b);
        return insets;
    }

    // ------------------------------------------------------------------ construcción de UI

    private View buildRoot() {
        LinearLayout root = ui.vertical();
        root.setBackgroundColor(Ui.BG);
        root.setOnApplyWindowInsetsListener(MainActivity::applyInsets);
        root.addView(buildHeader(), Ui.lp(MATCH, WRAP));

        body = new FrameLayout(this);
        listView = scroll(buildList());
        body.addView(listView, new FrameLayout.LayoutParams(MATCH, MATCH));
        root.addView(body, new LinearLayout.LayoutParams(MATCH, 0, 1f));
        return root;
    }

    private ScrollView scroll(View content) {
        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        s.setVerticalScrollBarEnabled(false);
        s.setOverScrollMode(View.OVER_SCROLL_NEVER);
        s.addView(content, new FrameLayout.LayoutParams(MATCH, WRAP));
        return s;
    }

    private View buildHeader() {
        LinearLayout h = ui.row();
        h.setPadding(ui.dp(16), ui.dp(10), ui.dp(10), ui.dp(10));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher_round);
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        h.addView(logo, Ui.lp(ui.dp(32), ui.dp(32)));

        TextView title = ui.text("Tasas", 22, Ui.TEXT, Ui.BOLD);
        LinearLayout.LayoutParams tlp = Ui.weight(1);
        tlp.leftMargin = ui.dp(10);
        h.addView(title, tlp);

        modeButton = ui.iconPill(R.drawable.ic_tabs, "Cambiar a modo Pestañas");
        modeButton.setOnClickListener(v -> {
            tick(v);
            showMode(mode == MODE_LIST ? MODE_TABS : MODE_LIST, true);
        });
        h.addView(modeButton, Ui.lp(ui.dp(46), ui.dp(32)));

        LinearLayout status = ui.row();
        status.setPadding(ui.dp(10), ui.dp(8), ui.dp(6), ui.dp(8));
        status.setBackground(ui.ripple(ui.rounded(0x00000000, 999, 0, 0), 999));
        status.setClickable(true);
        status.setFocusable(true);
        status.setContentDescription("Actualizar tasas");
        statusDot = new View(this);
        statusDrawable = ui.oval(Ui.YELLOW);
        statusDot.setBackground(statusDrawable);
        status.addView(statusDot, Ui.lp(ui.dp(8), ui.dp(8)));
        ageText = ui.text("", 11, Ui.TEXT2, Ui.MEDIUM);
        ageText.setSingleLine(true);
        ageText.setFontFeatureSettings("tnum");
        LinearLayout.LayoutParams alp = Ui.lp(WRAP, WRAP);
        alp.leftMargin = ui.dp(6);
        status.addView(ageText, alp);
        status.setOnClickListener(v -> refresh(true));
        h.addView(status, Ui.lp(WRAP, WRAP));
        return h;
    }

    private View buildList() {
        LinearLayout c = ui.vertical();
        c.setPadding(ui.dp(16), ui.dp(6), ui.dp(16), ui.dp(28));

        // Tarjeta de entrada
        LinearLayout in = ui.vertical();
        in.setBackground(ui.card());
        in.setPadding(ui.dp(18), ui.dp(12), ui.dp(18), ui.dp(20));
        LinearLayout inRow = ui.row();
        listInput = ui.amountInput(36, true);
        listInput.setContentDescription("Monto en Divisas");
        listInput.setText("5");
        listInput.setSelection(listInput.length());
        listInput.addTextChangedListener(watcher(this::recalcList));
        inRow.addView(listInput, Ui.weight(1));
        listBadge = ui.badge("DIVISAS");
        listBadge.setTextSize(11);
        inRow.addView(listBadge);
        in.addView(inRow, Ui.lp(MATCH, WRAP));
        c.addView(in, Ui.lp(MATCH, WRAP));

        // Botón flotante de intercambio, superpuesto entre la entrada y las tarjetas
        TextView swap = ui.swapButton();
        swap.setOnClickListener(this::swapList);
        LinearLayout.LayoutParams sp = Ui.lp(ui.dp(48), ui.dp(48));
        sp.gravity = Gravity.CENTER_HORIZONTAL;
        sp.topMargin = -ui.dp(16);
        sp.bottomMargin = -ui.dp(14);
        c.addView(swap, sp);

        for (int k = 0; k < Rates.COUNT; k++) {
            LinearLayout.LayoutParams p = Ui.lp(MATCH, WRAP);
            p.topMargin = k == 0 ? 0 : ui.dp(10);
            c.addView(buildRateCard(k), p);
        }

        // Montos rápidos
        LinearLayout chips = ui.row();
        int[] amounts = {1, 5, 10, 20, 50, 100};
        for (int a : amounts) {
            final String value = Integer.toString(a);
            TextView chip = ui.pill(value, 14, 12, Ui.CHIP_BG, Ui.CHIP_BORDER);
            chip.setFontFeatureSettings("tnum");
            chip.setOnClickListener(v -> {
                tick(v);
                listInput.setText(value);
                listInput.setSelection(listInput.length());
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ui.dp(40), 1f);
            cp.leftMargin = ui.dp(3);
            cp.rightMargin = ui.dp(3);
            chips.addView(chip, cp);
        }
        LinearLayout.LayoutParams chp = Ui.lp(MATCH, WRAP);
        chp.topMargin = ui.dp(16);
        chp.leftMargin = -ui.dp(3);
        chp.rightMargin = -ui.dp(3);
        c.addView(chips, chp);
        return c;
    }

    private View buildRateCard(int k) {
        final int kind = k;
        int accent = Ui.ACCENT[k];
        LinearLayout card = ui.row();
        card.setMinimumHeight(ui.dp(76));
        card.setBackground(ui.ripple(ui.card(), 16));
        card.setClickable(true);
        card.setFocusable(true);
        card.setPadding(ui.dp(10), ui.dp(14), ui.dp(16), ui.dp(14));
        card.setOnClickListener(v -> copy(kind, v));

        View bar = new View(this);
        bar.setBackground(ui.rounded(accent, 2, 0, 0));
        card.addView(bar, Ui.lp(ui.dp(4), MATCH));

        FrameLayout iconWrap = new FrameLayout(this);
        if (Ui.ICON_BG[k]) iconWrap.setBackground(ui.oval(Ui.alpha(accent, 0x24)));
        ImageView icon = new ImageView(this);
        icon.setImageResource(Ui.ICONS[k]);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int iconSize = ui.dp(Ui.ICON_DP[k]);
        iconWrap.addView(icon, new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER));
        LinearLayout.LayoutParams ip = Ui.lp(ui.dp(40), ui.dp(40));
        ip.leftMargin = ui.dp(12);
        card.addView(iconWrap, ip);

        LinearLayout texts = ui.vertical();
        texts.addView(ui.text(Ui.NAMES[k], 15, Ui.TEXT, Ui.MEDIUM));
        if (k == Rates.MANUAL) {
            LinearLayout r = ui.row();
            manualListInput = ui.amountInput(13, false);
            manualListInput.setContentDescription("Tasa manual");
            manualListInput.setBackground(ui.rounded(Ui.SURFACE, 8, Ui.BORDER, 1));
            manualListInput.setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(4));
            manualListInput.setMinWidth(ui.dp(72));
            manualListInput.setText(RateFormatter.editable(rates.get(Rates.MANUAL)));
            manualListInput.addTextChangedListener(watcher(() -> onManualEdited(manualListInput)));
            r.addView(manualListInput, Ui.lp(WRAP, WRAP));
            ImageView pencil = ui.icon(R.drawable.ic_edit, Ui.TEXT2);
            pencil.setContentDescription("Editar tasa manual");
            pencil.setOnClickListener(v -> editManual());
            // Ícono de 13dp con área táctil de 25dp.
            pencil.setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(6));
            LinearLayout.LayoutParams pp = Ui.lp(ui.dp(25), ui.dp(25));
            pp.leftMargin = ui.dp(1);
            r.addView(pencil, pp);
            LinearLayout.LayoutParams rp = Ui.lp(WRAP, WRAP);
            rp.topMargin = ui.dp(6);
            texts.addView(r, rp);
        } else {
            cardRate[k] = ui.text("", 12, Ui.TEXT2, Ui.MEDIUM);
            cardRate[k].setFontFeatureSettings("tnum");
            LinearLayout.LayoutParams rp = Ui.lp(WRAP, WRAP);
            rp.topMargin = ui.dp(6);
            texts.addView(cardRate[k], rp);
        }
        LinearLayout.LayoutParams tp = Ui.weight(1);
        tp.leftMargin = ui.dp(12);
        card.addView(texts, tp);

        LinearLayout right = ui.vertical();
        right.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        cardResult[k] = ui.money(21);
        cardResult[k].setGravity(Gravity.END);
        right.addView(cardResult[k], Ui.lp(WRAP, WRAP));
        LinearLayout meta = ui.row();
        cardCopy[k] = ui.icon(R.drawable.ic_copy, Ui.ICON_MUTED);
        cardCopy[k].setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        meta.addView(cardCopy[k], Ui.lp(ui.dp(12), ui.dp(12)));
        cardBadge[k] = ui.badge("BS");
        ui.accentBadge(cardBadge[k], accent);
        LinearLayout.LayoutParams bp = Ui.lp(WRAP, WRAP);
        bp.leftMargin = ui.dp(6);
        meta.addView(cardBadge[k], bp);
        LinearLayout.LayoutParams mlp = Ui.lp(WRAP, WRAP);
        mlp.topMargin = ui.dp(6);
        mlp.gravity = Gravity.END;
        right.addView(meta, mlp);
        LinearLayout.LayoutParams rlp = Ui.lp(WRAP, WRAP);
        rlp.leftMargin = ui.dp(8);
        card.addView(right, rlp);
        return card;
    }

    private View buildTabs() {
        LinearLayout c = ui.vertical();
        c.setPadding(ui.dp(16), ui.dp(6), ui.dp(16), ui.dp(28));

        LinearLayout bar = ui.row();
        bar.setBackground(ui.rounded(Ui.CARD, 14, Ui.BORDER, 1));
        bar.setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4));
        for (int k = 0; k < Rates.COUNT; k++) {
            final int kind = k;
            TextView t = ui.text(Ui.TAB_NAMES[k], 13, Ui.TEXT2, Ui.MEDIUM);
            t.setGravity(Gravity.CENTER);
            t.setClickable(true);
            t.setFocusable(true);
            t.setOnClickListener(v -> {
                if (tab != kind) {
                    tick(v);
                    selectTab(kind);
                }
            });
            tabViews[k] = t;
            bar.addView(t, new LinearLayout.LayoutParams(0, ui.dp(40), 1f));
        }
        c.addView(bar, Ui.lp(MATCH, WRAP));

        // Tasa personalizada (solo pestaña Manual)
        LinearLayout manual = ui.vertical();
        manual.setBackground(ui.card());
        manual.setPadding(ui.dp(18), ui.dp(14), ui.dp(18), ui.dp(14));
        manual.addView(ui.text("Tasa personalizada (Bs. por USD)", 12, Ui.TEXT2, Ui.MEDIUM));
        manualTabInput = ui.amountInput(22, true);
        manualTabInput.setText(RateFormatter.editable(rates.get(Rates.MANUAL)));
        manualTabInput.addTextChangedListener(watcher(() -> onManualEdited(manualTabInput)));
        LinearLayout.LayoutParams mip = Ui.lp(MATCH, WRAP);
        mip.topMargin = ui.dp(8);
        manual.addView(manualTabInput, mip);
        manualTabCard = manual;
        LinearLayout.LayoutParams mp = Ui.lp(MATCH, WRAP);
        mp.topMargin = ui.dp(12);
        c.addView(manual, mp);

        // Tarjeta destacada
        LinearLayout feat = ui.vertical();
        feat.setPadding(ui.dp(20), ui.dp(18), ui.dp(20), ui.dp(20));
        featuredLabel = ui.text("", 13, Ui.TEXT2, Ui.MEDIUM);
        feat.addView(featuredLabel);
        featuredValue = ui.money(40);
        LinearLayout.LayoutParams fvp = Ui.lp(WRAP, WRAP);
        fvp.topMargin = ui.dp(10);
        feat.addView(featuredValue, fvp);
        featuredSub = ui.text("", 12, Ui.TEXT2, Ui.MEDIUM);
        LinearLayout.LayoutParams fsp = Ui.lp(WRAP, WRAP);
        fsp.topMargin = ui.dp(6);
        feat.addView(featuredSub, fsp);
        featuredCard = feat;
        LinearLayout.LayoutParams fp = Ui.lp(MATCH, WRAP);
        fp.topMargin = ui.dp(12);
        c.addView(feat, fp);

        // Monto / Recibes
        topInput = ui.amountInput(30, true);
        topInput.setText("5");
        topInput.addTextChangedListener(watcher(() -> {
            if (syncing) return;
            lastEditedTop = true;
            syncFromTop();
        }));
        topBadge = ui.badge("USD");
        LinearLayout.LayoutParams tcp = Ui.lp(MATCH, WRAP);
        tcp.topMargin = ui.dp(12);
        c.addView(convCard("Monto", topInput, topBadge, true), tcp);

        TextView swap = ui.swapButton();
        swap.setOnClickListener(this::swapTabs);
        LinearLayout.LayoutParams sp = Ui.lp(ui.dp(48), ui.dp(48));
        sp.gravity = Gravity.CENTER_HORIZONTAL;
        sp.topMargin = -ui.dp(16);
        sp.bottomMargin = -ui.dp(16);
        c.addView(swap, sp);

        bottomInput = ui.amountInput(30, true);
        bottomInput.addTextChangedListener(watcher(() -> {
            if (syncing) return;
            lastEditedTop = false;
            syncFromBottom();
        }));
        bottomBadge = ui.badge("BS");
        c.addView(convCard("Recibes", bottomInput, bottomBadge, false), Ui.lp(MATCH, WRAP));
        return c;
    }

    private View convCard(String label, EditText input, TextView badge, boolean top) {
        LinearLayout card = ui.vertical();
        card.setBackground(ui.card());
        card.setPadding(ui.dp(18), ui.dp(top ? 16 : 22), ui.dp(18), ui.dp(top ? 22 : 16));
        card.addView(ui.text(label, 13, Ui.TEXT2, Ui.MEDIUM));
        LinearLayout r = ui.row();
        r.addView(input, Ui.weight(1));
        badge.setTextSize(11);
        r.addView(badge);
        LinearLayout.LayoutParams rp = Ui.lp(MATCH, WRAP);
        rp.topMargin = ui.dp(10);
        card.addView(r, rp);
        return card;
    }

    // ------------------------------------------------------------------ modos

    private void showMode(int m, boolean animate) {
        mode = m;
        repo.saveMode(m);
        hideKeyboard();
        if (m == MODE_TABS && tabsView == null) {
            tabsView = scroll(buildTabs());
            body.addView(tabsView, new FrameLayout.LayoutParams(MATCH, MATCH));
            selectTab(tab, false);
        }
        View show = m == MODE_LIST ? listView : tabsView;
        listView.setVisibility(m == MODE_LIST ? View.VISIBLE : View.GONE);
        if (tabsView != null) tabsView.setVisibility(m == MODE_TABS ? View.VISIBLE : View.GONE);
        modeButton.setImageResource(m == MODE_LIST ? R.drawable.ic_tabs : R.drawable.ic_list);
        modeButton.setContentDescription(m == MODE_LIST ? "Cambiar a modo Pestañas" : "Cambiar a modo Lista");

        String manual = RateFormatter.editable(rates.get(Rates.MANUAL));
        EditText target = m == MODE_LIST ? manualListInput : manualTabInput;
        if (target != null && RateCalculator.parseAmount(target.getText().toString()) != rates.get(Rates.MANUAL)) {
            setTextSilently(target, manual);
        }
        if (m == MODE_LIST) recalcList();
        else renderTabs();

        if (animate) {
            show.setAlpha(0f);
            show.animate().alpha(1f).setDuration(160).start();
        }
    }

    // ------------------------------------------------------------------ render

    private void renderRates() {
        for (int k = 0; k < Rates.COUNT; k++) {
            if (cardRate[k] != null) cardRate[k].setText(RateFormatter.format(rates.get(k)));
        }
        recalcList();
        if (tabsView != null) renderTabs();
    }

    private void recalcList() {
        if (listInput == null) return;
        double amount = RateCalculator.parseAmount(listInput.getText().toString());
        for (int k = 0; k < Rates.COUNT; k++) {
            double v = RateCalculator.convert(amount, rates.get(k), listToBs);
            cardValue[k] = v;
            cardResult[k].setText(Ui.amount(RateFormatter.format(v)));
            cardBadge[k].setText(listToBs ? "BS" : Ui.SYMBOLS[k]);
        }
    }

    private void setCopyIcon(int k, boolean copied) {
        cardCopy[k].setImageResource(copied ? R.drawable.ic_check : R.drawable.ic_copy);
        cardCopy[k].setImageTintList(ColorStateList.valueOf(copied ? Ui.GREEN : Ui.ICON_MUTED));
    }

    private void selectTab(int k) {
        selectTab(k, true);
    }

    private void selectTab(int k, boolean save) {
        tab = k;
        if (save) repo.saveTab(k);
        for (int i = 0; i < Rates.COUNT; i++) {
            TextView t = tabViews[i];
            if (i == k) {
                int accent = Ui.ACCENT[i];
                LayerDrawable bg = new LayerDrawable(new Drawable[] {
                        ui.rounded(Ui.alpha(accent, 0x1F), 10, Ui.alpha(accent, 0x55), 1),
                        ui.glow(accent, 46, 10, 0x55)});
                t.setBackground(bg);
                t.setTextColor(accent);
                t.setTypeface(Ui.BOLD);
            } else {
                t.setBackground(null);
                t.setTextColor(Ui.TEXT2);
                t.setTypeface(Ui.MEDIUM);
            }
        }
        manualTabCard.setVisibility(k == Rates.MANUAL ? View.VISIBLE : View.GONE);
        featuredCard.setBackground(ui.glowCard(Ui.ACCENT[k]));
        renderTabs();
    }

    private void renderTabs() {
        featuredLabel.setText("Tasa " + Ui.NAMES[tab]);
        featuredValue.setText(Ui.amount(RateFormatter.format(rates.get(tab))));
        featuredSub.setText("Bs. por " + Ui.SYMBOLS[tab]);
        topBadge.setText(tabsTopForeign ? Ui.SYMBOLS[tab] : "BS");
        bottomBadge.setText(tabsTopForeign ? "BS" : Ui.SYMBOLS[tab]);
        if (lastEditedTop) syncFromTop();
        else syncFromBottom();
    }

    /** Monto -> Recibes. */
    private void syncFromTop() {
        String src = topInput.getText().toString();
        double a = RateCalculator.parseAmount(src);
        double b = RateCalculator.convert(a, rates.get(tab), tabsTopForeign);
        setTextSilently(bottomInput, src.trim().isEmpty() ? "" : RateFormatter.editable(b));
    }

    /** Recibes -> Monto (operación inversa). */
    private void syncFromBottom() {
        String src = bottomInput.getText().toString();
        double b = RateCalculator.parseAmount(src);
        double a = RateCalculator.convert(b, rates.get(tab), !tabsTopForeign);
        setTextSilently(topInput, src.trim().isEmpty() ? "" : RateFormatter.editable(a));
    }

    /** Cambia el texto sin disparar los TextWatcher de sincronización (evita ciclos). */
    private void setTextSilently(EditText e, String s) {
        if (s.equals(e.getText().toString())) return;
        boolean prev = syncing;
        syncing = true;
        e.setText(s);
        if (e.hasFocus()) e.setSelection(e.length());
        syncing = prev;
    }

    // ------------------------------------------------------------------ acciones

    private void swapList(View v) {
        listToBs = !listToBs;
        listRotation += 180f;
        rotate(v, listRotation);
        listInput.setContentDescription(listToBs ? "Monto en Divisas" : "Monto en Bolívares");
        listBadge.setText(listToBs ? "DIVISAS" : "BS");
        recalcList();
    }

    private void swapTabs(View v) {
        tabsRotation += 180f;
        rotate(v, tabsRotation);
        String top = topInput.getText().toString();
        String bottom = bottomInput.getText().toString();
        tabsTopForeign = !tabsTopForeign;
        boolean prev = syncing;
        syncing = true;
        topInput.setText(bottom);
        bottomInput.setText(top);
        syncing = prev;
        if (topInput.hasFocus()) topInput.setSelection(topInput.length());
        if (bottomInput.hasFocus()) bottomInput.setSelection(bottomInput.length());
        lastEditedTop = true;
        renderTabs();
    }

    private void rotate(View v, float to) {
        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        v.animate().rotation(to).setDuration(320).setInterpolator(new DecelerateInterpolator(1.6f)).withLayer().start();
    }

    private void onManualEdited(EditText source) {
        if (syncing) return;
        if (repo.setManual(rates, source.getText().toString())) {
            recalcList();
            if (tabsView != null && tab == Rates.MANUAL) renderTabs();
        }
    }

    private void copy(int k, View card) {
        String value = RateFormatter.plain(cardValue[k]);
        ClipboardManager cm = getSystemService(ClipboardManager.class);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Tasas", value));
        confirm(card);

        setCopyIcon(k, true);
        if (copyReset[k] != null) main.removeCallbacks(copyReset[k]);
        Runnable reset = () -> {
            copyReset[k] = null;
            setCopyIcon(k, false);
        };
        copyReset[k] = reset;
        main.postDelayed(reset, COPIED_MS);
        card.announceForAccessibility("Copiado " + value);
    }

    /** El lápiz enfoca el campo de la tasa manual y abre el teclado. */
    private void editManual() {
        manualListInput.requestFocus();
        manualListInput.setSelection(manualListInput.length());
        InputMethodManager imm = getSystemService(InputMethodManager.class);
        if (imm != null) imm.showSoftInput(manualListInput, InputMethodManager.SHOW_IMPLICIT);
    }

    private void tick(View v) {
        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }

    private void confirm(View v) {
        v.performHapticFeedback(Build.VERSION.SDK_INT >= 30
                ? HapticFeedbackConstants.CONFIRM
                : HapticFeedbackConstants.VIRTUAL_KEY);
    }

    private void hideKeyboard() {
        View f = getCurrentFocus();
        if (f == null) return;
        InputMethodManager imm = getSystemService(InputMethodManager.class);
        if (imm != null) imm.hideSoftInputFromWindow(f.getWindowToken(), 0);
        f.clearFocus();
    }

    // ------------------------------------------------------------------ red

    private void refresh(boolean manual) {
        if (manual) confirm(statusDot);
        if (fetching || pool == null || pool.isShutdown()) return;
        fetching = true;
        lastAttempt = System.currentTimeMillis();
        setStatus(Ui.YELLOW, true);
        updateAge();

        final double[] out = new double[3]; // bcv, binance, euro
        final AtomicInteger pending = new AtomicInteger(2);
        final Runnable done = () -> main.post(() -> onFetched(out));
        pool.execute(() -> {
            double[] r = RateParser.parseDolarApi(RateFetcher.get(RateFetcher.DOLAR_API));
            out[0] = r[RateParser.USD];
            out[2] = r[RateParser.EUR];
            if (pending.decrementAndGet() == 0) done.run();
        });
        pool.execute(() -> {
            out[1] = RateParser.parseCriptoYa(RateFetcher.get(RateFetcher.CRIPTOYA));
            if (pending.decrementAndGet() == 0) done.run();
        });
    }

    private void onFetched(double[] out) {
        if (isFinishing() || isDestroyed()) return;
        fetching = false;
        boolean ok = repo.applyFetched(rates, out[0], out[1], out[2], System.currentTimeMillis());
        setStatus(ok ? Ui.GREEN : Ui.RED, false);
        if (ok) renderRates();
        updateAge();
    }

    private void setStatus(int color, boolean loading) {
        statusDrawable.setColor(color);
        if (loading) {
            if (pulse == null) {
                pulse = ObjectAnimator.ofFloat(statusDot, View.ALPHA, 1f, 0.25f);
                pulse.setDuration(550);
                pulse.setRepeatMode(ValueAnimator.REVERSE);
                pulse.setRepeatCount(ValueAnimator.INFINITE);
            }
            if (!pulse.isStarted()) pulse.start();
        } else {
            if (pulse != null) pulse.cancel();
            statusDot.setAlpha(1f);
        }
    }

    private void updateAge() {
        if (ageText == null) return;
        // El punto amarillo pulsante ya indica la actualización: se mantiene la edad corta.
        ageText.setText(RateFormatter.ageLabel(System.currentTimeMillis(), rates.updatedAt));
    }

    // ------------------------------------------------------------------ util

    private static TextWatcher watcher(Runnable r) {
        return new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                r.run();
            }
        };
    }
}

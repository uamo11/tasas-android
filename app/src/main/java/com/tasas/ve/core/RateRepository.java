package com.tasas.ve.core;

import java.util.HashMap;
import java.util.Map;

/** Persistencia lógica de tasas y preferencias de UI sobre un almacén clave/valor abstracto. */
public final class RateRepository {

    /** Almacén clave/valor (SharedPreferences en Android, HashMap en tests). */
    public interface Store {
        String get(String key);

        void put(Map<String, String> values);
    }

    static final String[] RATE_KEYS = {"rate.bcv", "rate.binance", "rate.euro", "rate.manual"};
    static final String KEY_UPDATED = "rate.updated";
    static final String KEY_MODE = "ui.mode";
    static final String KEY_TAB = "ui.tab";

    private final Store store;

    public RateRepository(Store store) {
        this.store = store;
    }

    /** Carga la caché; usa los valores por defecto si es la primera vez o hay datos inválidos. */
    public Rates load() {
        Rates r = new Rates();
        for (int k = 0; k < Rates.COUNT; k++) {
            r.set(k, parseDouble(store.get(RATE_KEYS[k])));
        }
        long t = parseLong(store.get(KEY_UPDATED));
        r.updatedAt = Math.max(t, 0);
        return r;
    }

    /**
     * Aplica tasas descargadas (0 = no disponible). Si al menos una es válida,
     * guarda en caché junto con el timestamp y devuelve true.
     */
    public boolean applyFetched(Rates r, double bcv, double binance, double euro, long nowMs) {
        Map<String, String> out = new HashMap<>();
        if (r.set(Rates.BCV, bcv)) out.put(RATE_KEYS[Rates.BCV], Double.toString(bcv));
        if (r.set(Rates.BINANCE, binance)) out.put(RATE_KEYS[Rates.BINANCE], Double.toString(binance));
        if (r.set(Rates.EURO, euro)) out.put(RATE_KEYS[Rates.EURO], Double.toString(euro));
        if (out.isEmpty()) return false;
        r.updatedAt = nowMs;
        out.put(KEY_UPDATED, Long.toString(nowMs));
        store.put(out);
        return true;
    }

    /**
     * Actualiza la tasa Manual desde el texto escrito por el usuario.
     * Devuelve false (sin cambios) si el valor es vacío, 0, negativo o inválido.
     */
    public boolean setManual(Rates r, String input) {
        double v = RateCalculator.parseAmount(input);
        if (!r.set(Rates.MANUAL, v)) return false;
        Map<String, String> out = new HashMap<>();
        out.put(RATE_KEYS[Rates.MANUAL], Double.toString(v));
        store.put(out);
        return true;
    }

    public int loadMode() {
        return clampInt(store.get(KEY_MODE), 0, 1);
    }

    public void saveMode(int mode) {
        putInt(KEY_MODE, mode);
    }

    public int loadTab() {
        return clampInt(store.get(KEY_TAB), 0, Rates.COUNT - 1);
    }

    public void saveTab(int tab) {
        putInt(KEY_TAB, tab);
    }

    private void putInt(String key, int v) {
        Map<String, String> out = new HashMap<>();
        out.put(key, Integer.toString(v));
        store.put(out);
    }

    private static int clampInt(String s, int min, int max) {
        long v = parseLong(s);
        return v < min || v > max ? min : (int) v;
    }

    private static double parseDouble(String s) {
        if (s == null) return 0;
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static long parseLong(String s) {
        if (s == null) return 0;
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}

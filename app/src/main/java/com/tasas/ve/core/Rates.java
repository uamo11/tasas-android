package com.tasas.ve.core;

/** Tasas actuales en Bs por unidad de divisa. */
public final class Rates {
    public static final int BCV = 0, BINANCE = 1, EURO = 2, MANUAL = 3, COUNT = 4;

    private static final double[] DEFAULTS = {500.00, 670.00, 595.00, 500.00};

    private final double[] values = DEFAULTS.clone();
    /** Momento (ms epoch) de la última actualización exitosa desde la red; 0 = nunca. */
    public long updatedAt;

    public static double defaultFor(int kind) {
        return DEFAULTS[kind];
    }

    public double get(int kind) {
        return values[kind];
    }

    /** Solo acepta valores positivos y finitos; devuelve true si se aplicó. */
    public boolean set(int kind, double value) {
        if (!RateCalculator.isPositive(value)) return false;
        values[kind] = value;
        return true;
    }
}

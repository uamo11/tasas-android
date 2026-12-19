package com.tasas.ve.core;

/** Cálculos de conversión Divisas &lt;-&gt; Bolívares, protegidos ante entradas inválidas. */
public final class RateCalculator {
    private static final int MAX_INPUT = 32;

    private RateCalculator() {}

    /** true si es un número finito mayor que 0. */
    public static boolean isPositive(double v) {
        return v > 0 && !Double.isInfinite(v) && !Double.isNaN(v);
    }

    /** Divisas -&gt; Bs. */
    public static double toBolivares(double amount, double rate) {
        return convert(amount, rate, true);
    }

    /** Bs -&gt; Divisas (protegido contra división por cero). */
    public static double toForeign(double bolivares, double rate) {
        return convert(bolivares, rate, false);
    }

    /**
     * Convierte {@code amount} con {@code rate} (Bs por unidad de divisa).
     * Devuelve 0 si el monto o la tasa son 0, negativos, NaN o infinitos.
     */
    public static double convert(double amount, double rate, boolean toBolivares) {
        if (!isPositive(amount) || !isPositive(rate)) return 0;
        double r = toBolivares ? amount * rate : amount / rate;
        return isPositive(r) ? r : 0;
    }

    /**
     * Interpreta un monto escrito por el usuario. Acepta coma o punto decimal y
     * separadores de miles ("1.234,56", "1,234.56", "5,5", "5.5").
     * Devuelve 0 si está vacío, es negativo o inválido.
     */
    public static double parseAmount(String raw) {
        if (raw == null) return 0;
        String s = raw.trim().replace(" ", "").replace(" ", "");
        if (s.isEmpty() || s.length() > MAX_INPUT) return 0;

        int lastDot = s.lastIndexOf('.');
        int lastComma = s.lastIndexOf(',');
        String n;
        if (lastDot >= 0 && lastComma >= 0) {
            boolean commaDecimal = lastComma > lastDot;
            int decimalAt = commaDecimal ? lastComma : lastDot;
            char thousands = commaDecimal ? '.' : ',';
            if (!validGrouping(s.substring(0, decimalAt), thousands)) return 0;
            n = s.substring(0, decimalAt).replace(String.valueOf(thousands), "")
                    + "." + s.substring(decimalAt + 1);
        } else if (lastComma >= 0) {
            n = count(s, ',') > 1 ? grouped(s, ',') : s.replace(',', '.');
        } else if (lastDot >= 0) {
            n = count(s, '.') > 1 ? grouped(s, '.') : s;
        } else {
            n = s;
        }
        if (n == null) return 0;

        int digits = 0;
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            if (c >= '0' && c <= '9') digits++;
            else if (c != '.') return 0; // rechaza signos, letras, exponentes...
        }
        if (digits == 0 || count(n, '.') > 1) return 0;
        try {
            double v = Double.parseDouble(n);
            return isPositive(v) ? v : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** "1.234.567" -&gt; "1234567"; null si los grupos de miles no son válidos. */
    private static String grouped(String s, char sep) {
        return validGrouping(s, sep) ? s.replace(String.valueOf(sep), "") : null;
    }

    /** Valida "1.234.567": primer grupo de 1-3 dígitos y el resto de exactamente 3. */
    private static boolean validGrouping(String intPart, char sep) {
        if (intPart.indexOf(sep) < 0) return true;
        String[] groups = intPart.split(sep == '.' ? "\\." : ",", -1);
        if (groups[0].isEmpty() || groups[0].length() > 3) return false;
        for (int i = 1; i < groups.length; i++) {
            if (groups[i].length() != 3) return false;
        }
        return true;
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }
}

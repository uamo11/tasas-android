package com.tasas.ve.core;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Formateo financiero venezolano: miles con '.', decimales con ',' y 2 decimales exactos. */
public final class RateFormatter {
    private RateFormatter() {}

    /** 4703.849 -&gt; "4.703,85". NaN/Infinito -&gt; "0,00". */
    public static String format(double value) {
        return build(value, true);
    }

    /** Número limpio para copiar al portapapeles: 4703.849 -&gt; "4703,85". */
    public static String plain(double value) {
        return build(value, false);
    }

    /** Valor editable sin ceros sobrantes: 5.0 -&gt; "5", 4703.8 -&gt; "4703,8". */
    public static String editable(double value) {
        String s = plain(value);
        int comma = s.indexOf(',');
        int end = s.length();
        while (end > comma + 1 && s.charAt(end - 1) == '0') end--;
        if (end == comma + 1) end = comma;
        return s.substring(0, end);
    }

    /** Índice donde empieza la parte decimal (",85"), o -1. */
    public static int decimalStart(String formatted) {
        return formatted == null ? -1 : formatted.lastIndexOf(',');
    }

    /** Microtexto de antigüedad: "Ahora", "Hace 5 min", "Hace 2 h", "Hace 3 d". */
    public static String ageLabel(long nowMs, long updatedMs) {
        if (updatedMs <= 0) return "Sin datos";
        long minutes = Math.max(0, nowMs - updatedMs) / 60_000L;
        if (minutes < 1) return "Ahora";
        if (minutes < 60) return "Hace " + minutes + " min";
        long hours = minutes / 60;
        if (hours < 24) return "Hace " + hours + " h";
        return "Hace " + (hours / 24) + " d";
    }

    private static String build(double value, boolean group) {
        if (Double.isNaN(value) || Double.isInfinite(value)) value = 0;
        BigDecimal bd = BigDecimal.valueOf(Math.abs(value)).setScale(2, RoundingMode.HALF_UP);
        String p = bd.toPlainString();
        int dot = p.indexOf('.');
        String intPart = p.substring(0, dot);
        String decPart = p.substring(dot + 1);

        StringBuilder sb = new StringBuilder(p.length() + 6);
        if (value < 0 && bd.signum() != 0) sb.append('-');
        int len = intPart.length();
        for (int i = 0; i < len; i++) {
            if (group && i > 0 && (len - i) % 3 == 0) sb.append('.');
            sb.append(intPart.charAt(i));
        }
        return sb.append(',').append(decPart).toString();
    }
}

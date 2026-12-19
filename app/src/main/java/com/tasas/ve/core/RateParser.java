package com.tasas.ve.core;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Extrae tasas de las respuestas de DolarAPI y CriptoYa. Nunca lanza excepciones. */
public final class RateParser {
    /** Índices del arreglo devuelto por {@link #parseDolarApi(String)}. */
    public static final int USD = 0, EUR = 1;

    private RateParser() {}

    /**
     * Parsea {@code https://ve.dolarapi.com/v1/cotizaciones}.
     *
     * @return {@code {usd, eur}} con el campo {@code promedio}; 0 si falta o es inválido.
     */
    public static double[] parseDolarApi(String json) {
        double usd = 0, eur = 0;
        boolean usdOfficial = false, eurOfficial = false;
        for (Object item : asList(safeParse(json))) {
            if (!(item instanceof Map)) continue;
            Map<?, ?> m = (Map<?, ?>) item;
            double promedio = positive(m.get("promedio"));
            if (promedio <= 0) continue;
            Object fuente = m.get("fuente");
            boolean official = fuente == null || "oficial".equalsIgnoreCase(String.valueOf(fuente));
            String moneda = m.get("moneda") instanceof String ? (String) m.get("moneda") : "";
            if ("USD".equalsIgnoreCase(moneda)) {
                if (usd == 0 || (official && !usdOfficial)) {
                    usd = promedio;
                    usdOfficial = official;
                }
            } else if ("EUR".equalsIgnoreCase(moneda)) {
                if (eur == 0 || (official && !eurOfficial)) {
                    eur = promedio;
                    eurOfficial = official;
                }
            }
        }
        return new double[] {usd, eur};
    }

    /**
     * Parsea {@code https://criptoya.com/api/binancep2p/USDT/VES/1}.
     *
     * @return el campo {@code ask}; 0 si falta o es inválido.
     */
    public static double parseCriptoYa(String json) {
        Object root = safeParse(json);
        if (!(root instanceof Map)) return 0;
        return positive(((Map<?, ?>) root).get("ask"));
    }

    private static Object safeParse(String json) {
        if (json == null || json.isEmpty()) return null;
        try {
            return MiniJson.parse(json);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static List<?> asList(Object root) {
        if (root instanceof List) return (List<?>) root;
        if (root instanceof Map) return Collections.singletonList(root);
        return Collections.emptyList();
    }

    /** Devuelve el valor si es un número finito positivo; si no, 0. */
    static double positive(Object o) {
        double v;
        if (o instanceof Number) v = ((Number) o).doubleValue();
        else if (o instanceof String) v = RateCalculator.parseAmount((String) o);
        else return 0;
        return RateCalculator.isPositive(v) ? v : 0;
    }
}

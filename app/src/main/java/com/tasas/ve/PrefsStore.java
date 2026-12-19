package com.tasas.ve;

import android.content.SharedPreferences;

import com.tasas.ve.core.RateRepository;

import java.util.Map;

/** Implementación de {@link RateRepository.Store} sobre SharedPreferences. */
final class PrefsStore implements RateRepository.Store {
    private final SharedPreferences prefs;

    PrefsStore(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    @Override
    public String get(String key) {
        try {
            return prefs.getString(key, null);
        } catch (ClassCastException e) {
            return null;
        }
    }

    @Override
    public void put(Map<String, String> values) {
        SharedPreferences.Editor e = prefs.edit();
        for (Map.Entry<String, String> it : values.entrySet()) e.putString(it.getKey(), it.getValue());
        e.apply();
    }
}

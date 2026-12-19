package com.tasas.ve.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

public class RateRepositoryTest {
    private static final double EPS = 1e-9;

    /** Almacén en memoria que simula SharedPreferences. */
    private static final class MemoryStore implements RateRepository.Store {
        final Map<String, String> data = new HashMap<>();
        int writes;

        @Override
        public String get(String key) {
            return data.get(key);
        }

        @Override
        public void put(Map<String, String> values) {
            writes++;
            data.putAll(values);
        }
    }

    private MemoryStore store;
    private RateRepository repo;

    @Before
    public void setUp() {
        store = new MemoryStore();
        repo = new RateRepository(store);
    }

    @Test
    public void firstLaunchUsesDefaults() {
        Rates r = repo.load();
        assertEquals(500.00, r.get(Rates.BCV), EPS);
        assertEquals(670.00, r.get(Rates.BINANCE), EPS);
        assertEquals(595.00, r.get(Rates.EURO), EPS);
        assertEquals(500.00, r.get(Rates.MANUAL), EPS);
        assertEquals(0, r.updatedAt);
    }

    @Test
    public void corruptedCacheFallsBackToDefaults() {
        store.data.put("rate.bcv", "abc");
        store.data.put("rate.binance", "-3");
        store.data.put("rate.euro", "0");
        store.data.put("rate.manual", "NaN");
        store.data.put("rate.updated", "xyz");
        Rates r = repo.load();
        assertEquals(500.00, r.get(Rates.BCV), EPS);
        assertEquals(670.00, r.get(Rates.BINANCE), EPS);
        assertEquals(595.00, r.get(Rates.EURO), EPS);
        assertEquals(500.00, r.get(Rates.MANUAL), EPS);
        assertEquals(0, r.updatedAt);
    }

    @Test
    public void applyFetched_persistsAndReloads() {
        Rates r = repo.load();
        assertTrue(repo.applyFetched(r, 940.7704, 1097.535, 1006.784, 123456L));
        assertEquals(123456L, r.updatedAt);

        Rates reloaded = new RateRepository(store).load();
        assertEquals(940.7704, reloaded.get(Rates.BCV), EPS);
        assertEquals(1097.535, reloaded.get(Rates.BINANCE), EPS);
        assertEquals(1006.784, reloaded.get(Rates.EURO), EPS);
        assertEquals(123456L, reloaded.updatedAt);
    }

    @Test
    public void applyFetched_partialSuccessKeepsOthers() {
        Rates r = repo.load();
        assertTrue(repo.applyFetched(r, 0, 1100, 0, 99L));
        assertEquals(500.00, r.get(Rates.BCV), EPS);
        assertEquals(1100, r.get(Rates.BINANCE), EPS);
        assertEquals(595.00, r.get(Rates.EURO), EPS);
        assertEquals(99L, repo.load().updatedAt);
    }

    @Test
    public void applyFetched_totalFailureDoesNotTouchCache() {
        Rates r = repo.load();
        assertFalse(repo.applyFetched(r, 0, -1, Double.NaN, 99L));
        assertEquals(0, r.updatedAt);
        assertEquals(0, store.writes);
    }

    @Test
    public void manualRate_updateAndPersist() {
        Rates r = repo.load();
        assertTrue(repo.setManual(r, "650,5"));
        assertEquals(650.5, r.get(Rates.MANUAL), EPS);
        assertEquals(650.5, new RateRepository(store).load().get(Rates.MANUAL), EPS);

        assertTrue(repo.setManual(r, "1.020,75"));
        assertEquals(1020.75, new RateRepository(store).load().get(Rates.MANUAL), EPS);
    }

    @Test
    public void manualRate_invalidInputKeepsPrevious() {
        Rates r = repo.load();
        assertTrue(repo.setManual(r, "700"));
        int writes = store.writes;
        String[] bad = {"", "0", "-3", "abc", null, ",", "0,00"};
        for (String s : bad) {
            assertFalse("input=" + s, repo.setManual(r, s));
            assertEquals(700, r.get(Rates.MANUAL), EPS);
        }
        assertEquals(writes, store.writes);
        assertEquals(700, new RateRepository(store).load().get(Rates.MANUAL), EPS);
    }

    @Test
    public void manualRate_notOverwrittenByFetch() {
        Rates r = repo.load();
        repo.setManual(r, "812,3");
        repo.applyFetched(r, 940, 1100, 1000, 1L);
        assertEquals(812.3, repo.load().get(Rates.MANUAL), EPS);
    }

    @Test
    public void manualRate_usedInConversion() {
        Rates r = repo.load();
        repo.setManual(r, "600");
        assertEquals(3000, RateCalculator.toBolivares(5, r.get(Rates.MANUAL)), EPS);
        assertEquals(5, RateCalculator.toForeign(3000, r.get(Rates.MANUAL)), EPS);
    }

    @Test
    public void uiPreferences() {
        assertEquals(0, repo.loadMode());
        assertEquals(0, repo.loadTab());
        repo.saveMode(1);
        repo.saveTab(3);
        assertEquals(1, repo.loadMode());
        assertEquals(3, repo.loadTab());
        store.data.put("ui.tab", "9");
        store.data.put("ui.mode", "-1");
        assertEquals(0, repo.loadTab());
        assertEquals(0, repo.loadMode());
    }
}

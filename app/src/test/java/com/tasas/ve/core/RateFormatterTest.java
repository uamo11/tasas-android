package com.tasas.ve.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class RateFormatterTest {

    @Test
    public void format_thousandsAndTwoDecimals() {
        assertEquals("4.703,85", RateFormatter.format(4703.852));
        assertEquals("940,77", RateFormatter.format(940.7704));
        assertEquals("1.234.567,89", RateFormatter.format(1234567.891));
        assertEquals("1.000,00", RateFormatter.format(1000));
        assertEquals("100,00", RateFormatter.format(100));
        assertEquals("0,00", RateFormatter.format(0));
        assertEquals("5,50", RateFormatter.format(5.5));
        assertEquals("999.999.999,99", RateFormatter.format(999999999.99));
    }

    @Test
    public void format_roundsHalfUp() {
        assertEquals("0,01", RateFormatter.format(0.005));
        assertEquals("2,68", RateFormatter.format(2.675));
        assertEquals("1,00", RateFormatter.format(0.999));
        assertEquals("1.000,00", RateFormatter.format(999.995));
    }

    @Test
    public void format_invalidAndNegative() {
        assertEquals("0,00", RateFormatter.format(Double.NaN));
        assertEquals("0,00", RateFormatter.format(Double.POSITIVE_INFINITY));
        assertEquals("-1.234,50", RateFormatter.format(-1234.5));
        assertEquals("0,00", RateFormatter.format(-0.001));
    }

    @Test
    public void plain_forClipboard() {
        assertEquals("4703,85", RateFormatter.plain(4703.852));
        assertEquals("1234567,89", RateFormatter.plain(1234567.891));
        assertEquals("0,00", RateFormatter.plain(0));
    }

    @Test
    public void editable_stripsTrailingZeros() {
        assertEquals("5", RateFormatter.editable(5));
        assertEquals("4703,8", RateFormatter.editable(4703.8));
        assertEquals("4703,85", RateFormatter.editable(4703.852));
        assertEquals("0", RateFormatter.editable(0));
        assertEquals("100", RateFormatter.editable(100));
    }

    @Test
    public void editable_isParseable() {
        double[] values = {5, 940.77, 1234567.89, 0.01};
        for (double v : values) {
            assertEquals(v, RateCalculator.parseAmount(RateFormatter.editable(v)), 1e-9);
            assertEquals(v, RateCalculator.parseAmount(RateFormatter.format(v)), 1e-9);
        }
    }

    @Test
    public void decimalStart() {
        assertEquals(5, RateFormatter.decimalStart("4.703,85"));
        assertEquals(-1, RateFormatter.decimalStart("abc"));
        assertEquals(-1, RateFormatter.decimalStart(null));
    }

    @Test
    public void ageLabel() {
        long now = 1_800_000_000_000L;
        assertEquals("—", RateFormatter.ageLabel(now, 0));
        assertEquals("Ahora", RateFormatter.ageLabel(now, now - 30_000));
        assertEquals("Ahora", RateFormatter.ageLabel(now, now + 60_000)); // reloj desfasado
        assertEquals("1m", RateFormatter.ageLabel(now, now - 60_000));
        assertEquals("5m", RateFormatter.ageLabel(now, now - 5 * 60_000 - 59_000));
        assertEquals("59m", RateFormatter.ageLabel(now, now - 59 * 60_000));
        assertEquals("1h", RateFormatter.ageLabel(now, now - 60 * 60_000));
        assertEquals("2h", RateFormatter.ageLabel(now, now - 2 * 3_600_000L));
        assertEquals("23h", RateFormatter.ageLabel(now, now - 23 * 3_600_000L - 59 * 60_000));
        assertEquals("2d", RateFormatter.ageLabel(now, now - 48 * 3_600_000L));
    }
}

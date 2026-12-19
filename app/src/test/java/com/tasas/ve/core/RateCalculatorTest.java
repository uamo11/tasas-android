package com.tasas.ve.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RateCalculatorTest {
    private static final double EPS = 1e-9;

    @Test
    public void direct_foreignToBolivares() {
        assertEquals(4703.852, RateCalculator.toBolivares(5, 940.7704), EPS);
        assertEquals(2500.0, RateCalculator.convert(5, 500, true), EPS);
    }

    @Test
    public void inverse_bolivaresToForeign() {
        assertEquals(5.0, RateCalculator.toForeign(2500, 500), EPS);
        assertEquals(1.0, RateCalculator.convert(940.7704, 940.7704, false), EPS);
    }

    @Test
    public void roundTrip() {
        double bs = RateCalculator.toBolivares(123.45, 670);
        assertEquals(123.45, RateCalculator.toForeign(bs, 670), 1e-9);
    }

    @Test
    public void divisionByZeroIsSafe() {
        assertEquals(0, RateCalculator.toForeign(1000, 0), EPS);
        assertEquals(0, RateCalculator.toBolivares(1000, 0), EPS);
    }

    @Test
    public void negativeAndInvalidValuesReturnZero() {
        assertEquals(0, RateCalculator.toBolivares(-5, 500), EPS);
        assertEquals(0, RateCalculator.toBolivares(5, -500), EPS);
        assertEquals(0, RateCalculator.toForeign(-5, 500), EPS);
        assertEquals(0, RateCalculator.toBolivares(Double.NaN, 500), EPS);
        assertEquals(0, RateCalculator.toBolivares(5, Double.POSITIVE_INFINITY), EPS);
        assertEquals(0, RateCalculator.toBolivares(Double.MAX_VALUE, Double.MAX_VALUE), EPS);
        assertEquals(0, RateCalculator.toBolivares(0, 500), EPS);
    }

    @Test
    public void isPositive() {
        assertTrue(RateCalculator.isPositive(0.01));
        assertFalse(RateCalculator.isPositive(0));
        assertFalse(RateCalculator.isPositive(-1));
        assertFalse(RateCalculator.isPositive(Double.NaN));
        assertFalse(RateCalculator.isPositive(Double.NEGATIVE_INFINITY));
    }

    @Test
    public void parseAmount_basic() {
        assertEquals(5, RateCalculator.parseAmount("5"), EPS);
        assertEquals(5.5, RateCalculator.parseAmount("5,5"), EPS);
        assertEquals(5.5, RateCalculator.parseAmount("5.5"), EPS);
        assertEquals(0.5, RateCalculator.parseAmount(",5"), EPS);
        assertEquals(5, RateCalculator.parseAmount("5,"), EPS);
        assertEquals(12.34, RateCalculator.parseAmount("  12,34  "), EPS);
    }

    @Test
    public void parseAmount_thousandSeparators() {
        assertEquals(4703.85, RateCalculator.parseAmount("4.703,85"), EPS);
        assertEquals(4703.85, RateCalculator.parseAmount("4,703.85"), EPS);
        assertEquals(1234567.89, RateCalculator.parseAmount("1.234.567,89"), EPS);
        assertEquals(1234567, RateCalculator.parseAmount("1.234.567"), EPS);
        assertEquals(1234567, RateCalculator.parseAmount("1,234,567"), EPS);
        assertEquals(1000, RateCalculator.parseAmount("1 000"), EPS);
    }

    @Test
    public void parseAmount_emptyNegativeInvalid() {
        String[] bad = {null, "", "   ", "-5", "abc", "1e5", "5..", ".", ",", "Infinity", "NaN", "0", "0,00",
                "12a", "+5", "1.2.3,4,5", "123456789012345678901234567890123"};
        for (String s : bad) {
            assertEquals("input=" + s, 0, RateCalculator.parseAmount(s), EPS);
        }
    }
}

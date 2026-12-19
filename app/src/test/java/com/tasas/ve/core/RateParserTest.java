package com.tasas.ve.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.List;
import java.util.Map;

import org.junit.Test;

public class RateParserTest {
    private static final double EPS = 1e-9;

    /** Respuesta real de https://ve.dolarapi.com/v1/cotizaciones. */
    private static final String DOLAR_API_REAL = "[\n"
            + "  {\n"
            + "    \"moneda\": \"USD\",\n"
            + "    \"fuente\": \"oficial\",\n"
            + "    \"nombre\": \"D\u00f3lar\",\n"
            + "    \"compra\": null,\n"
            + "    \"venta\": null,\n"
            + "    \"promedio\": 940.7704,\n"
            + "    \"fechaActualizacion\": \"2026-12-18T00:00:00-04:00\"\n"
            + "  },\n"
            + "  {\n"
            + "    \"moneda\": \"EUR\",\n"
            + "    \"fuente\": \"oficial\",\n"
            + "    \"nombre\": \"Euro\",\n"
            + "    \"compra\": null,\n"
            + "    \"venta\": null,\n"
            + "    \"promedio\": 1006.78425896,\n"
            + "    \"fechaActualizacion\": \"2026-12-18T00:00:00-04:00\"\n"
            + "  }\n"
            + "]";

    /** Respuesta real de https://criptoya.com/api/binancep2p/USDT/VES/1. */
    private static final String CRIPTOYA_REAL =
            "{\"ask\":1097.535,\"totalAsk\":1097.535,\"bid\":1096.5,\"totalBid\":1096.5,\"time\":1797712840}";

    // ---------------------------------------------------------------- DolarAPI

    @Test
    public void dolarApi_realResponse() {
        double[] r = RateParser.parseDolarApi(DOLAR_API_REAL);
        assertEquals(940.7704, r[RateParser.USD], EPS);
        assertEquals(1006.78425896, r[RateParser.EUR], EPS);
    }

    @Test
    public void dolarApi_orderIndependentAndCaseInsensitive() {
        String json = "[{\"moneda\":\"eur\",\"promedio\":600.5},{\"moneda\":\"usd\",\"promedio\":550.25}]";
        double[] r = RateParser.parseDolarApi(json);
        assertEquals(550.25, r[RateParser.USD], EPS);
        assertEquals(600.5, r[RateParser.EUR], EPS);
    }

    @Test
    public void dolarApi_prefersOfficialSource() {
        String json = "[{\"moneda\":\"USD\",\"fuente\":\"paralelo\",\"promedio\":999},"
                + "{\"moneda\":\"USD\",\"fuente\":\"oficial\",\"promedio\":940.77}]";
        assertEquals(940.77, RateParser.parseDolarApi(json)[RateParser.USD], EPS);
    }

    @Test
    public void dolarApi_singleObjectRoot() {
        double[] r = RateParser.parseDolarApi("{\"moneda\":\"USD\",\"promedio\":123.45}");
        assertEquals(123.45, r[RateParser.USD], EPS);
        assertEquals(0, r[RateParser.EUR], EPS);
    }

    @Test
    public void dolarApi_numericString() {
        double[] r = RateParser.parseDolarApi("[{\"moneda\":\"USD\",\"promedio\":\"940.77\"}]");
        assertEquals(940.77, r[RateParser.USD], EPS);
    }

    @Test
    public void dolarApi_missingFields() {
        String json = "[{\"moneda\":\"USD\"},{\"promedio\":500},{\"moneda\":\"EUR\",\"promedio\":null}]";
        double[] r = RateParser.parseDolarApi(json);
        assertEquals(0, r[RateParser.USD], EPS);
        assertEquals(0, r[RateParser.EUR], EPS);
    }

    @Test
    public void dolarApi_zeroAndNegativeRatesIgnored() {
        String json = "[{\"moneda\":\"USD\",\"promedio\":0},{\"moneda\":\"EUR\",\"promedio\":-10}]";
        double[] r = RateParser.parseDolarApi(json);
        assertEquals(0, r[RateParser.USD], EPS);
        assertEquals(0, r[RateParser.EUR], EPS);
    }

    @Test
    public void dolarApi_zeroEntryDoesNotHideValidOne() {
        String json = "[{\"moneda\":\"USD\",\"promedio\":0},{\"moneda\":\"USD\",\"promedio\":940.5}]";
        assertEquals(940.5, RateParser.parseDolarApi(json)[RateParser.USD], EPS);
    }

    @Test
    public void dolarApi_malformedNeverThrows() {
        String[] bad = {null, "", "   ", "[", "{", "[{\"moneda\":\"USD\",\"promedio\":}]",
                "<html>502 Bad Gateway</html>", "null", "true", "42", "\"texto\"",
                "[1,2,3]", "[{\"moneda\":\"USD\",\"promedio\":940.77}", "[{}]extra"};
        for (String json : bad) {
            double[] r = RateParser.parseDolarApi(json);
            assertEquals("json=" + json, 2, r.length);
            assertEquals("json=" + json, 0, r[RateParser.USD], EPS);
            assertEquals("json=" + json, 0, r[RateParser.EUR], EPS);
        }
    }

    // ---------------------------------------------------------------- CriptoYa

    @Test
    public void criptoYa_realResponse() {
        assertEquals(1097.535, RateParser.parseCriptoYa(CRIPTOYA_REAL), EPS);
    }

    @Test
    public void criptoYa_missingAsk() {
        assertEquals(0, RateParser.parseCriptoYa("{\"bid\":1096.5,\"time\":1}"), EPS);
    }

    @Test
    public void criptoYa_zeroNullNegativeAsk() {
        assertEquals(0, RateParser.parseCriptoYa("{\"ask\":0}"), EPS);
        assertEquals(0, RateParser.parseCriptoYa("{\"ask\":null}"), EPS);
        assertEquals(0, RateParser.parseCriptoYa("{\"ask\":-5}"), EPS);
        assertEquals(0, RateParser.parseCriptoYa("{\"ask\":\"abc\"}"), EPS);
    }

    @Test
    public void criptoYa_malformedNeverThrows() {
        String[] bad = {null, "", "{", "{\"ask\":}", "[{\"ask\":1}]", "Too Many Requests", "{\"ask\":1e}"};
        for (String json : bad) {
            assertEquals("json=" + json, 0, RateParser.parseCriptoYa(json), EPS);
        }
    }

    // ---------------------------------------------------------------- MiniJson

    @Test
    public void miniJson_parsesStructures() {
        Object root = MiniJson.parse(" {\"a\":[1,2.5,-3e2],\"b\":{\"c\":true,\"d\":false,\"e\":null},"
                + "\"s\":\"D\\u00f3lar \\\"x\\\"\\n\"} ");
        assertTrue(root instanceof Map);
        Map<?, ?> m = (Map<?, ?>) root;
        List<?> a = (List<?>) m.get("a");
        assertEquals(3, a.size());
        assertEquals(-300.0, (Double) a.get(2), EPS);
        Map<?, ?> b = (Map<?, ?>) m.get("b");
        assertEquals(Boolean.TRUE, b.get("c"));
        assertEquals(Boolean.FALSE, b.get("d"));
        assertNull(b.get("e"));
        assertEquals("D\u00f3lar \"x\"\n", m.get("s"));
    }

    @Test
    public void miniJson_rejectsMalformed() {
        String[] bad = {"{\"a\":1,}", "[1,]", "{a:1}", "\"sin cerrar", "tru", "[1 2]", "{\"a\" 1}", "01x"};
        for (String json : bad) {
            try {
                MiniJson.parse(json);
                fail("Debió fallar: " + json);
            } catch (IllegalArgumentException expected) {
                // ok
            }
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void miniJson_rejectsDeepNesting() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 200; i++) sb.append('[');
        for (int i = 0; i < 200; i++) sb.append(']');
        MiniJson.parse(sb.toString());
    }
}

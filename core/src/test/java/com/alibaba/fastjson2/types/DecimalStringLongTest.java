package com.alibaba.fastjson2.types;

import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class DecimalStringLongTest {
    @Test
    public void truncateWithoutRoundingThroughDouble() {
        assertLong("9007199254740993.0", 9007199254740993L);
        assertLong("9.00000000001e18", 9000000000010000000L);
        assertLong("12.99999999999999999", 12L);
        assertLong("-12.99999999999999999", -12L);
        assertLong("9223372036854775806.5", Long.MAX_VALUE - 1);
        assertLong("-9223372036854775807.9", Long.MIN_VALUE + 1);
    }

    @Test
    public void preserveExistingConversions() {
        assertLong("9223372036854775808.0", Long.MAX_VALUE);
        assertLong("-9223372036854775809.0", Long.MIN_VALUE);
        assertLong("1.0e100", Long.MAX_VALUE);
        assertLong("-1.0e100", Long.MIN_VALUE);
        assertLong(" 12.5 ", 12L);
        assertLong("1.5f", 1L);
        assertLong("0x1.0p3", 8L);
    }

    @Test
    public void rejectNonAsciiDecimalDigits() {
        String text = "１２.３";
        JSONObject object = JSONObject.of("value", text);
        JSONArray array = JSONArray.of(text);
        assertThrows(NumberFormatException.class, () -> object.getLong("value"));
        assertThrows(NumberFormatException.class, () -> object.getLongValue("value"));
        assertThrows(NumberFormatException.class, () -> array.getLong(0));
        assertThrows(NumberFormatException.class, () -> array.getLongValue(0));
    }

    private static void assertLong(String text, long expected) {
        JSONObject object = JSONObject.of("value", text);
        JSONArray array = JSONArray.of(text);
        assertEquals(expected, object.getLong("value").longValue());
        assertEquals(expected, object.getLongValue("value"));
        assertEquals(expected, array.getLong(0).longValue());
        assertEquals(expected, array.getLongValue(0));
    }
}

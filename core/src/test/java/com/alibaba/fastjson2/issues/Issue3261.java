package com.alibaba.fastjson2.issues;

import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONReader;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

public class Issue3261 {
    @Test
    public void testSignOnly() {
        for (String value : new String[]{"\"-\"", "\"+\""}) {
            byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
            assertThrows(JSONException.class, () -> JSONReader.of(value.toCharArray()).readInt32Value());
            assertThrows(JSONException.class, () -> JSONReader.of(value.toCharArray()).readInt64Value());
            assertThrows(JSONException.class, () -> JSONReader.of(bytes).readInt32Value());
            assertThrows(JSONException.class, () -> JSONReader.of(bytes).readInt64Value());
        }
    }

    @Test
    public void testSignedNumbers() {
        assertEquals(0, JSONReader.of("\"-0\"").readInt32Value());
        assertEquals(15L, JSONReader.of("\"+15\"").readInt64Value());
        assertEquals(Integer.MIN_VALUE, JSONReader.of("-2147483648").readInt32Value());
        assertEquals(Long.MIN_VALUE, JSONReader.of("-9223372036854775808").readInt64Value());
    }
}

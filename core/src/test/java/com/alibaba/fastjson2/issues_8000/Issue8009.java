package com.alibaba.fastjson2.issues_8000;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class Issue8009 {
    @Test
    public void testTopLevelQuotedStringToNumericAtEndOfInput() {
        // String input (JSONReaderASCII) and byte[] input ending exactly at the closing quote
        assertEquals(1234, JSON.parseObject("\"1,234\"", Integer.class));
        assertEquals(1234, JSON.parseObject("\"1,234\"".getBytes(StandardCharsets.UTF_8), Integer.class));
        assertEquals(1234L, JSON.parseObject("\"1,234\"", Long.class));
        assertEquals(123, JSON.parseObject("\" 123 \"", Integer.class));

        // Trailing whitespace up to end of input
        assertEquals(1234, JSON.parseObject("\"1,234\"  ", Integer.class));
        assertEquals(1234, JSON.parseObject("\"1,234\"  ".getBytes(StandardCharsets.UTF_8), Integer.class));

        // char[] input (JSONReaderUTF16) already handled this
        assertEquals(1234, JSON.parseObject("\"1,234\"".toCharArray(), Integer.class));
    }

    @Test
    public void testTopLevelQuotedNonNumericStringThrowsJSONException() {
        assertThrows(JSONException.class, () -> JSON.parseObject("\"abc\"", Integer.class));
        assertThrows(JSONException.class,
                () -> JSON.parseObject("\"abc\"".getBytes(StandardCharsets.UTF_8), Integer.class));

        // Non-ASCII bytes select JSONReaderUTF8
        assertThrows(JSONException.class,
                () -> JSON.parseObject("\"abcé\"".getBytes(StandardCharsets.UTF_8), Integer.class));
    }
}

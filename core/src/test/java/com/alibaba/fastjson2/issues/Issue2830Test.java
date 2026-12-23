package com.alibaba.fastjson2.issues;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

public class Issue2830Test {
    @Test
    public void blockComment() {
        String input = "{\"id\": /*before*/ 42, \"name\":\"ok\"}";
        assertEquals(42, JSON.parseObject(input).getIntValue("id"));
        assertEquals("ok", JSON.parseObject(input.getBytes(StandardCharsets.UTF_8)).getString("name"));
    }

    @Test
    public void lineComment() {
        String input = "{\"id\": // before value\n42}";
        assertEquals(42, JSON.parseObject(input).getIntValue("id"));
        assertEquals(42, JSON.parseObject(input.getBytes(StandardCharsets.UTF_8)).getIntValue("id"));
    }

    @Test
    public void nestedValue() {
        String input = "{\"items\": /*a*/ /*b*/ [1, 2]}";
        assertEquals(2, JSON.parseObject(input).getJSONArray("items").size());
    }

    @Test
    public void malformed() {
        assertThrows(JSONException.class, () -> JSON.parseObject("{\"id\": /invalid 42}"));
    }
}

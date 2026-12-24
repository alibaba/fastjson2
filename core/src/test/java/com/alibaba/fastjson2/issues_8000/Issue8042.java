package com.alibaba.fastjson2.issues_8000;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class Issue8042 {
    @Test
    public void testUtcDateTimeString() {
        String str = "\"2024-01-02T03:04:05Z\"";
        LocalTime expected = LocalTime.of(3, 4, 5);

        assertEquals(expected, JSON.parseObject(str, LocalTime.class));
        assertEquals(expected, JSON.parseObject(str.getBytes(StandardCharsets.UTF_8), LocalTime.class));
        assertEquals(expected, JSON.parseObject(str.toCharArray(), LocalTime.class));
        assertEquals(expected, JSON.parseObject("{\"time\":" + str + "}", Bean.class).time);
        assertEquals(expected, JSON.parseObject("{\"time\":" + str + "}").getObject("time", LocalTime.class));
    }

    @Test
    public void testInvalidString() {
        String[] inputs = {
                "\"abcdefghijklmnopqrs\"",
                "\"abcdefghijklmnopqrst\""
        };
        for (String str : inputs) {
            assertThrows(JSONException.class, () -> JSON.parseObject(str, LocalTime.class));
            assertThrows(JSONException.class, () -> JSON.parseObject(str.getBytes(StandardCharsets.UTF_8), LocalTime.class));
            assertThrows(JSONException.class, () -> JSON.parseObject(str.toCharArray(), LocalTime.class));
        }
    }

    public static class Bean {
        public LocalTime time;
    }
}

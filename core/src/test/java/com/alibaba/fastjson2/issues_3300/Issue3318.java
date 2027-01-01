package com.alibaba.fastjson2.issues_3300;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONFactory;
import com.alibaba.fastjson2.JSONReader;
import com.alibaba.fastjson2.annotation.JSONField;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@Tag("regression")
@Tag("date")
public class Issue3318 {
    private static final String MILLIS = "yyyy-MM-dd HH:mm:ss.SSS";

    public static class Request {
        @JSONField(format = "yyyy-MM-dd HH:mm:ss")
        public LocalDateTime planStartTime;
        public LocalDateTime updatedAt;
    }

    @Test
    public void fieldFormatOverridesDefault() {
        String json = "{\"planStartTime\":\"2025-01-25 01:29:30\",\"updatedAt\":\"2025-01-25 01:29:30.123\"}";
        Request request = JSON.parseObject(json, Request.class, MILLIS);

        LocalDateTime start = LocalDateTime.of(2025, 1, 25, 1, 29, 30);
        assertEquals(start, request.planStartTime);
        assertEquals(start.withNano(123_000_000), request.updatedAt);
    }

    @Test
    public void readerFormatStillAppliesToOtherInputs() {
        String json = "{\"planStartTime\":\"2025-01-25 01:29:30.123\"}";
        LocalDateTime expected = LocalDateTime.of(2025, 1, 25, 1, 29, 30, 123_000_000);
        assertEquals(expected, JSON.parseObject(json, Request.class, MILLIS).planStartTime);
    }

    @Test
    public void numericTimestamps() {
        JSONReader.Context context = JSONFactory.createReadContext();
        context.setZoneId(ZoneOffset.UTC);
        context.setDateFormat("unixtime");

        LocalDateTime expected = LocalDateTime.of(2025, 1, 25, 1, 29, 30);
        assertEquals(expected, JSON.parseObject("{\"planStartTime\":1737768570000}", Request.class, context).planStartTime);
        assertEquals(expected, JSON.parseObject("{\"planStartTime\":\"1737768570\"}", Request.class, context).planStartTime);
    }

    @Test
    public void nullValues() {
        assertNull(JSON.parseObject("{\"planStartTime\":null}", Request.class, MILLIS).planStartTime);
        assertNull(JSON.parseObject("{\"planStartTime\":\"null\"}", Request.class, MILLIS).planStartTime);
    }

    @Test
    public void emptyStringAsNull() {
        assertNull(JSON.parseObject("{\"planStartTime\":\"\"}", Request.class, MILLIS,
                JSONReader.Feature.EmptyStringAsNull).planStartTime);
        assertNull(JSON.parseObject("{\"planStartTime\":\"   \"}", Request.class, MILLIS,
                JSONReader.Feature.TrimString, JSONReader.Feature.EmptyStringAsNull).planStartTime);
    }
}

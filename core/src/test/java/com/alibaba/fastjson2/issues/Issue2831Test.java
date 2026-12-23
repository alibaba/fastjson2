package com.alibaba.fastjson2.issues;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONFactory;
import com.alibaba.fastjson2.JSONReader;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

public class Issue2831Test {
    @Test
    public void utcWithAndWithoutFraction() {
        JSONReader.Context context = JSONFactory.createReadContext();
        context.setZoneId(ZoneOffset.ofHours(8));
        LocalDateTime expected = LocalDateTime.of(2024, 7, 29, 1, 20, 30);
        assertEquals(expected, JSONReader.of("\"2024-07-28T17:20:30Z\"", context).readLocalDateTime());
        assertEquals(expected, JSONReader.of("\"2024-07-28T17:20:30.000Z\"", context).readLocalDateTime());
    }

    @Test
    public void localTime() {
        assertEquals(LocalDateTime.of(2024, 7, 28, 17, 20, 30),
                JSON.parseObject("\"2024-07-28T17:20:30\"", LocalDateTime.class));
    }
}

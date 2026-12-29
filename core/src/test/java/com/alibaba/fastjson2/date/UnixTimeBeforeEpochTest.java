package com.alibaba.fastjson2.date;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONFactory;
import com.alibaba.fastjson2.JSONWriter;
import com.alibaba.fastjson2.annotation.JSONField;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Calendar;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("date")
public class UnixTimeBeforeEpochTest {
    @Test
    public void unixTimeUsesTheSecondContainingTheInstant() {
        for (long millis : new long[]{-1001, -1000, -999, -1, 0, 1, 999, 1000}) {
            Instant instant = Instant.ofEpochMilli(millis);
            String expected = Long.toString(instant.getEpochSecond());
            Calendar calendar = Calendar.getInstance();
            calendar.setTimeInMillis(millis);
            Object[] values = {
                    instant, instant.atOffset(ZoneOffset.ofHours(8)), instant.atZone(ZoneOffset.UTC),
                    new Date(millis), calendar, new Timestamp(millis),
                    new java.sql.Date(millis), new java.sql.Time(millis)
            };
            for (Object value : values) {
                String type = value.getClass().getName();
                assertEquals(expected, JSON.toJSONString(value, "unixtime"), type);
                assertEquals(expected, new String(JSON.toJSONBytes(value, "unixtime"), StandardCharsets.UTF_8), type);
            }
        }
    }

    @Test
    public void lastNanosecondBeforeEpoch() {
        assertEquals("-1", JSON.toJSONString(Instant.EPOCH.minusNanos(1), "unixtime"));
    }

    @Test
    public void localTimesUseTheConfiguredZone() {
        JSONWriter.Context context = JSONFactory.createWriteContext();
        context.setZoneId(ZoneOffset.ofHours(1));
        context.setDateFormat("unixtime");
        LocalTime time = LocalTime.of(0, 59, 59, 999_999_999);
        assertEquals("-1", JSON.toJSONString(time, context));
        assertEquals("-1", JSON.toJSONString(LocalDateTime.of(1970, 1, 1, 0, 59, 59, 999_999_999), context));
    }

    @Test
    public void fieldFormatPreservesTheDifferenceBetweenSecondsAndMillis() {
        Event event = new Event();
        assertEquals("{\"millis\":-1001,\"seconds\":-2}", JSON.toJSONString(event));
    }

    public static class Event {
        @JSONField(format = "millis")
        public Date millis = new Date(-1001);

        @JSONField(format = "unixtime")
        public Date seconds = new Date(-1001);
    }
}

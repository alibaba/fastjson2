package com.alibaba.fastjson2.issues_3800;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONB;
import com.alibaba.fastjson2.JSONFactory;
import com.alibaba.fastjson2.JSONReader;
import com.alibaba.fastjson2.annotation.JSONField;
import com.alibaba.fastjson2.reader.ObjectReader;
import com.alibaba.fastjson2.reader.ObjectReaderProvider;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Type;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;

import static com.alibaba.fastjson2.JSONReader.Feature.SupportSmartMatch;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

@Tag("regression")
public class Issue3871 {
    @Test
    public void embeddedJsonAfterSmartMatch() {
        JSONArray array = JSON.parseArray("[{\"manager\":\"{\\\"name\\\":\\\"Tom\\\"}\"}]");
        String json = "{\"MANAGER\":{\"name\":\"Jim\"}}";
        byte[] jsonb = JSONB.fromJSONString("{\"MANAGER\":{\"name\":\"Bob\"}}");

        assertEquals("Jim", JSON.parseObject(json, Holder.class, SupportSmartMatch).manager.name);
        assertEquals("Tom", array.toJavaList(Holder.class).get(0).manager.name);
        assertEquals("Bob", JSONB.parseObject(jsonb, Holder.class, SupportSmartMatch).manager.name);
        assertEquals("Tom", array.toJavaList(Holder.class).get(0).manager.name);
        assertEquals("Jim", JSON.parseObject(json, Holder.class, SupportSmartMatch).manager.name);
        assertEquals("Tom", array.toJavaList(Holder.class).get(0).manager.name);

        assertEquals("Jim", JSON.parseObject("{\"name\":\"Jim\"}", Unwrapped.class).manager.name);
        assertEquals("Tom", array.toJavaList(Unwrapped.class).get(0).manager.name);
    }

    @Test
    public void formattedFieldsAfterSmartMatch() {
        byte[] jsonb = JSONB.fromJSONString("{\"DATE\":\"2026-12-26\",\"DATA\":\"AQID\"}");
        String json = "{\"DATE\":\"27|12|2026\",\"DATA\":\"BAUG\"}";

        Formatted first = JSONB.parseObject(jsonb, Formatted.class, SupportSmartMatch);
        assertEquals(LocalDate.of(2026, 12, 26), first.date);
        assertArrayEquals(new byte[]{1, 2, 3}, first.data);

        Formatted text = JSON.parseObject(json, Formatted.class, SupportSmartMatch);
        assertEquals(LocalDate.of(2026, 12, 27), text.date);
        assertArrayEquals(new byte[]{4, 5, 6}, text.data);

        Formatted last = JSONB.parseObject(jsonb, Formatted.class, SupportSmartMatch);
        assertEquals(first.date, last.date);
        assertArrayEquals(first.data, last.data);
    }

    @Test
    public void configuredReadersAndContainers() {
        ObjectReaderProvider provider = new ObjectReaderProvider();
        SpecialMap registered = new SpecialMap();
        provider.register(SpecialMap.class, (reader, type, name, features) -> {
            reader.skipValue();
            return registered;
        });
        JSONReader.Context context = JSONFactory.createReadContext(provider, SupportSmartMatch);
        JSON.parseObject("{\"map\":{}}", Configured.class, context);
        String json = "{\"MANAGER\":\"Jim\",\"MAP\":{},\"queue\":[1,2]}";
        Configured parsed = JSON.parseObject(json, Configured.class, context);
        assertEquals("custom Jim", parsed.manager.name);
        assertSame(registered, parsed.map);
        assertArrayEquals(new Integer[]{1, 2}, parsed.queue.toArray());
    }

    public static class Manager {
        public String name;
    }

    public static class Holder {
        public Manager manager;
    }

    public static class Unwrapped {
        @JSONField(unwrapped = true)
        public Manager manager;
    }

    public static class Formatted {
        @JSONField(format = "dd|MM|yyyy")
        public LocalDate date;
        @JSONField(format = "base64")
        public byte[] data;
    }

    public static class Configured {
        @JSONField(deserializeUsing = ManagerReader.class)
        public Manager manager;
        public SpecialMap map;
        @JSONField(deserializeFeatures = JSONReader.Feature.ErrorOnDuplicateKeys)
        public ArrayDeque<Integer> queue;
    }

    public static class SpecialMap
            extends LinkedHashMap<String, String> {
    }

    public static class ManagerReader
            implements ObjectReader<Manager> {
        @Override
        public Manager readObject(JSONReader reader, Type type, Object fieldName, long features) {
            Manager manager = new Manager();
            manager.name = "custom " + reader.readString();
            return manager;
        }
    }
}

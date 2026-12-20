package com.alibaba.fastjson2.issues_3300;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONB;
import com.alibaba.fastjson2.JSONWriter;
import com.alibaba.fastjson2.annotation.JSONField;
import com.alibaba.fastjson2.writer.ObjectWriter;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("regression")
@Tag("annotation")
public class Issue3308 {
    @Test
    public void testSerializeUsing() {
        Packet packet = new Packet();
        String expected = "{\"body\":\"abc\",\"raw\":[97,98,99]}";
        assertEquals(expected, JSON.toJSONString(packet));
        assertEquals(expected, new String(JSON.toJSONBytes(packet), StandardCharsets.UTF_8));
    }

    @Test
    public void testBase64() {
        assertEquals("{\"body\":\"abc\",\"raw\":\"YWJj\"}",
                JSON.toJSONString(new Packet(), JSONWriter.Feature.WriteByteArrayAsBase64));
    }

    @Test
    public void testJSONB() {
        byte[] bytes = JSONB.toBytes(new Packet());
        assertEquals("abc", JSONB.parseObject(bytes).get("body"));
    }

    public static class Packet {
        @JSONField(serializeUsing = TextWriter.class)
        public byte[] body = {97, 98, 99};
        public byte[] raw = {97, 98, 99};
    }

    public static class TextWriter
            implements ObjectWriter<byte[]> {
        @Override
        public void write(JSONWriter writer, Object object, Object fieldName, Type fieldType, long features) {
            writer.writeString(new String((byte[]) object, StandardCharsets.UTF_8));
        }
    }
}

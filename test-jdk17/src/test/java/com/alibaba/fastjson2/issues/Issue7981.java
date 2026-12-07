package com.alibaba.fastjson2.issues;

import com.alibaba.fastjson2.JSONB;
import com.alibaba.fastjson2.JSONReader;
import com.alibaba.fastjson2.JSONWriter;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class Issue7981 {
    public record RecordWithTags(String name, List<String> tags) {
    }

    @Test
    public void testRecordWithArraysList() {
        RecordWithTags value = new RecordWithTags("a", Arrays.asList("t"));
        byte[] bytes = JSONB.toBytes(value, JSONWriter.Feature.WriteClassName);

        RecordWithTags decoded = JSONB.parseObject(
                bytes,
                RecordWithTags.class,
                JSONReader.Feature.SupportAutoType
        );

        assertEquals(value, decoded);
    }
}

package com.alibaba.fastjson2.issues_7900;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONFactory;
import com.alibaba.fastjson2.JSONWriter;
import com.alibaba.fastjson2.annotation.JSONField;
import com.alibaba.fastjson2.filter.ValueFilter;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("issues")
public class Issue7990 {
    public static class Broken {
        @JSONField(serializeFeatures = JSONWriter.Feature.NotWriteEmptyArray)
        public Object failing = new Object() {
            public String getBad() {
                throw new RuntimeException("boom");
            }
        };
    }

    public static class Page {
        public List<String> list = Collections.emptyList();
    }

    @Test
    public void failedWriteKeepsFieldFeaturesOutOfTheContext() {
        JSONWriter.Context context = JSONFactory.createWriteContext();
        // a filter sends the write through FieldWriterObject.write
        context.configFilter((ValueFilter) (object, name, value) -> value);

        assertThrows(RuntimeException.class, () -> JSON.writeTo(new ByteArrayOutputStream(), new Broken(), context));

        assertFalse(context.isEnabled(JSONWriter.Feature.NotWriteEmptyArray));
        assertEquals("{\"list\":[]}", JSON.toJSONString(new Page(), context));
    }
}

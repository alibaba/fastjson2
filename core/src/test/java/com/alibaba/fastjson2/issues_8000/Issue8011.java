package com.alibaba.fastjson2.issues_8000;

import com.alibaba.fastjson2.JSONB;
import com.alibaba.fastjson2.JSONReader;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("regression")
@Tag("jsonb")
public class Issue8011 {
    public static class Wrapper {
        public Map<String, Object> ext;
    }

    @Test
    public void testNonAsciiFirstKeyWithSupportAutoType() {
        Map<String, Object> inner = new LinkedHashMap<>();
        inner.put("\u4e2d\u6587\u952e\u503c", 1);

        Map<String, Object> ext = new LinkedHashMap<>();
        ext.put("k", inner);

        Wrapper wrapper = new Wrapper();
        wrapper.ext = ext;

        byte[] bytes = JSONB.toBytes(wrapper);
        Wrapper parsed = JSONB.parseObject(bytes, Wrapper.class, JSONReader.Feature.SupportAutoType);

        assertEquals(inner, parsed.ext.get("k"));
    }

    @Test
    public void testAsciiFirstKeyWithSupportAutoType() {
        Map<String, Object> inner = new LinkedHashMap<>();
        inner.put("a", 1);
        inner.put("\u4e2d\u6587\u952e\u503c", 2);

        Map<String, Object> ext = new LinkedHashMap<>();
        ext.put("k", inner);

        Wrapper wrapper = new Wrapper();
        wrapper.ext = ext;

        byte[] bytes = JSONB.toBytes(wrapper);
        Wrapper parsed = JSONB.parseObject(bytes, Wrapper.class, JSONReader.Feature.SupportAutoType);

        assertEquals(inner, parsed.ext.get("k"));
    }
}

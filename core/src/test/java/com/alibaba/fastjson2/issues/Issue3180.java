package com.alibaba.fastjson2.issues;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class Issue3180 {
    public static class Bean {
        public int id;
    }

    @Test
    public void testObjectIsNotAnArrayOfBeans() {
        assertThrows(JSONException.class, () -> JSON.parseArray("{\"id\":1}", Bean.class));
        assertEquals(1, JSON.parseArray("[{\"id\":1}]", Bean.class).get(0).id);
    }

    @Test
    public void testStringFallback() {
        assertEquals("{}", JSON.parseArray("{}", String.class).get(0));
        assertEquals("value", JSON.parseArray("\"value\"", String.class).get(0));
        assertNull(JSON.parseArray("null", Bean.class));
    }
}

package com.alibaba.fastjson2.issues_2700;

import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONWriter;
import com.alibaba.fastjson2.annotation.JSONField;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("regression")
@Tag("date")
@Tag("annotation")
public class Issue2792 {
    @Test
    public void nullMillisDate() {
        Bean bean = new Bean();
        assertFalse(JSONObject.from(bean).containsKey("date"));

        JSONObject object = JSONObject.from(bean, JSONWriter.Feature.WriteNulls);
        assertTrue(object.containsKey("date"));
        assertNull(object.get("date"));
    }

    @Test
    public void millisDate() {
        Bean bean = new Bean();
        bean.date = new Date(1234L);
        assertEquals(1234L, JSONObject.from(bean).get("date"));
    }

    public static class Bean {
        @JSONField(format = "millis")
        public Date date;
    }
}

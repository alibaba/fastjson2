package com.alibaba.fastjson2.issues_7000;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONReader;
import com.alibaba.fastjson2.TestUtils;
import com.alibaba.fastjson2.annotation.JSONField;
import com.alibaba.fastjson2.annotation.JSONType;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class Issue7683 {
    @JSONType(typeKey = "kind", seeAlso = Flag.class)
    public interface Item {
    }

    @JSONType(typeName = "flag")
    public static class Flag implements Item {
        @JSONField(name = "null")
        public boolean value;
    }

    @Test
    public void testNullFieldAfterTypeKey() {
        String text = "{\"kind\":\"flag\",\"null\" :true}";
        assertTrue(((Flag) JSON.parseObject(text, Item.class)).value);
        assertTrue(((Flag) JSON.parseObject(text.getBytes(StandardCharsets.UTF_8), Item.class)).value);
        assertTrue(((Flag) JSON.parseObject(text.toCharArray(), Item.class)).value);
    }

    @Test
    public void testFieldNamesAreNotValues() {
        for (String name : new String[]{"null", ""}) {
            for (JSONReader reader : TestUtils.createJSONReaders4("{\"" + name + "\":1}")) {
                assertTrue(reader.nextIfObjectStart());
                assertFalse(reader.nextIfNullOrEmptyString());
                assertEquals(name, reader.readFieldName());
            }
        }
    }
}

package com.alibaba.fastjson2.jsonpath;

import com.alibaba.fastjson2.*;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("jsonpath")
public class RangeIndexTest {
    @Test
    public void eval_object_array() {
        Integer[] array = {100, 101, 102, 103, 104, 105};
        JSONArray list = JSONArray.of(100, 101, 102, 103, 104, 105);
        String json = JSON.toJSONString(list);
        byte[] jsonb = JSONB.toBytes(list);

        assertRange("$[1:3]", "[101,102]", array, list, json, jsonb);
        assertRange("$[-3:0]", "[103,104,105]", array, list, json, jsonb);
        assertRange("$[-3:-1]", "[103,104]", array, list, json, jsonb);
        assertRange("$[0:0]", "[]", array, list, json, jsonb);
        assertRange("$[4:10]", "[104,105]", array, list, json, jsonb);
        assertRange("$[-10:-4]", "[100,101]", array, list, json, jsonb);
        assertRange("$[3:]", "[103,104,105]", array, list, json, jsonb);
        assertRange("$[:1]", "[100]", array, list, json, jsonb);
        assertRange("$[:-3]", "[100,101,102]", array, list, json, jsonb);
    }

    private void assertRange(String path, String expected, Object[] array,
                             JSONArray list, String json, byte[] jsonb) {
        JSONPath jsonPath = JSONPath.of(path);
        assertEquals(expected, JSON.toJSONString(jsonPath.eval(array)), path);
        assertEquals(expected, JSON.toJSONString(jsonPath.eval(list)), path);
        assertEquals(expected, JSON.toJSONString(jsonPath.extract(json)), path);
        assertEquals(expected, JSON.toJSONString(jsonPath.extract(JSONReader.ofJSONB(jsonb))), path);
    }

    @Test
    public void set() {
        JSONPath jsonPath = JSONPath.of("$[1:3]");

        JSONArray array = JSONArray.of(100, 101, 102, 103, 104, 105);
        jsonPath.set(array, 999);

        assertEquals("[100,999,999,103,104,105]", array.toJSONString());
    }

    @Test
    public void set1() {
        JSONPath jsonPath = JSONPath.of("$[-3:0]");

        JSONArray array = JSONArray.of(100, 101, 102, 103, 104, 105);
        jsonPath.set(array, 999);

        assertEquals("[100,101,102,999,999,999]", array.toJSONString());
    }

    @Test
    public void set_array() {
        JSONPath jsonPath = JSONPath.of("$[1:3]");

        int[] array = new int[] {100, 101, 102, 103, 104, 105};
        jsonPath.set(array, 999);

        assertEquals("[100,999,999,103,104,105]", JSON.toJSONString(array));
    }

    @Test
    public void set_array_1() {
        JSONPath jsonPath = JSONPath.of("$[-3:-1]");

        int[] array = new int[] {100, 101, 102, 103, 104, 105};
        jsonPath.set(array, 999);

        assertEquals("[100,101,102,999,999,105]", JSON.toJSONString(array));
    }

    @Test
    public void setCallback() {
        JSONPath jsonPath = JSONPath.of("$[1:3]");

        JSONArray array = JSONArray.of(100, 101, 102, 103, 104, 105);
        jsonPath.setCallback(array, e -> ((Integer) e) + 1);

        assertEquals("[100,102,103,103,104,105]", array.toJSONString());
    }

    @Test
    public void setCallback_1() {
        JSONPath jsonPath = JSONPath.of("$[-3:0]");

        JSONArray array = JSONArray.of(100, 101, 102, 103, 104, 105);
        jsonPath.setCallback(array, e -> ((Integer) e) + 1);

        assertEquals("[100,101,102,104,105,106]", array.toJSONString());
    }

    @Test
    public void setCallback_array() {
        JSONPath jsonPath = JSONPath.of("$[1:3]");

        int[] array = new int[] {100, 101, 102, 103, 104, 105};
        jsonPath.setCallback(array, e -> ((Integer) e) + 1);

        assertEquals("[100,102,103,103,104,105]", JSON.toJSONString(array));
    }

    @Test
    public void setCallback_array_1() {
        JSONPath jsonPath = JSONPath.of("$[-3:0]");

        int[] array = new int[] {100, 101, 102, 103, 104, 105};
        jsonPath.setCallback(array, e -> ((Integer) e) + 1);

        assertEquals("[100,101,102,104,105,106]", JSON.toJSONString(array));
    }

    @Test
    public void error_set() {
        JSONPath jsonPath = JSONPath.of("$[1:3]");

        assertThrows(
                JSONException.class,
                () -> jsonPath.set(JSONObject.of(), 1)
        );
    }

    @Test
    public void error_setCallback() {
        JSONPath jsonPath = JSONPath.of("$[1:3]");

        assertThrows(
                JSONException.class,
                () -> jsonPath.setCallback(JSONObject.of(), e -> ((Integer) e) + 1)
        );
    }

    @Test
    public void error_remove() {
        JSONPath jsonPath = JSONPath.of("$[1:3]");

        assertThrows(
                JSONException.class,
                () -> jsonPath.remove(JSONObject.of())
        );
    }
}

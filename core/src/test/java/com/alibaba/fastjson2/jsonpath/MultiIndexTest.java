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
public class MultiIndexTest {
    @Test
    public void set() {
        JSONPath jsonPath = JSONPath.of("$[1,3]");

        JSONArray array = JSONArray.of(100, 101, 102, 103, 104, 105);
        jsonPath.set(array, 999);

        assertEquals("[100,999,102,999,104,105]", array.toJSONString());
    }

    @Test
    public void set1() {
        JSONPath jsonPath = JSONPath.of("$[1,2,3]");

        JSONArray array = JSONArray.of(100, 101, 102, 103, 104, 105);
        jsonPath.set(array, 999);

        assertEquals("[100,999,999,999,104,105]", array.toJSONString());
    }

    @Test
    public void set_array() {
        JSONPath jsonPath = JSONPath.of("$[1,3]");

        int[] array = new int[] {100, 101, 102, 103, 104, 105};
        jsonPath.set(array, 999);

        assertEquals("[100,999,102,999,104,105]", JSON.toJSONString(array));
    }

    @Test
    public void set_array_1() {
        JSONPath jsonPath = JSONPath.of("$[1,2,3]");

        int[] array = new int[] {100, 101, 102, 103, 104, 105};
        jsonPath.set(array, 999);

        assertEquals("[100,999,999,999,104,105]", JSON.toJSONString(array));
    }

    @Test
    public void setCallback() {
        JSONPath jsonPath = JSONPath.of("$[1,3]");

        JSONArray array = JSONArray.of(100, 101, 102, 103, 104, 105);
        jsonPath.setCallback(array, e -> ((Integer) e) + 100);

        assertEquals("[100,201,102,203,104,105]", array.toJSONString());
    }

    @Test
    public void setCallback_1() {
        JSONPath jsonPath = JSONPath.of("$[1,2,3]");

        JSONArray array = JSONArray.of(100, 101, 102, 103, 104, 105);
        jsonPath.setCallback(array, e -> ((Integer) e) + 100);

        assertEquals("[100,201,202,203,104,105]", array.toJSONString());
    }

    @Test
    public void setCallback_array() {
        JSONPath jsonPath = JSONPath.of("$[1,3]");

        int[] array = new int[] {100, 101, 102, 103, 104, 105};
        jsonPath.setCallback(array, e -> ((Integer) e) + 100);

        assertEquals("[100,201,102,203,104,105]", JSON.toJSONString(array));
    }

    @Test
    public void setCallback_array_1() {
        JSONPath jsonPath = JSONPath.of("$[1,2,3]");

        int[] array = new int[] {100, 101, 102, 103, 104, 105};
        jsonPath.setCallback(array, e -> ((Integer) e) + 100);

        assertEquals("[100,201,202,203,104,105]", JSON.toJSONString(array));
    }

    @Test
    public void set_negative() {
        JSONArray array = JSONArray.of(100, 101, 102, 103, 104, 105);
        JSONPath.of("$[0,-1]").set(array, 999);
        assertEquals("[999,101,102,103,104,999]", array.toJSONString());
    }

    @Test
    public void set_array_negative() {
        int[] array = new int[] {100, 101, 102, 103, 104, 105};
        JSONPath.of("$[0,-1]").set(array, 999);
        assertEquals("[999,101,102,103,104,999]", JSON.toJSONString(array));

        Object[] objects = new Object[] {100, 101, 102};
        JSONPath.of("$[-3,-2]").set(objects, 999);
        assertEquals("[999,999,102]", JSON.toJSONString(objects));
    }

    @Test
    public void setCallback_negative() {
        JSONArray array = JSONArray.of(100, 101, 102, 103, 104, 105);
        JSONPath.of("$[1,-2]").setCallback(array, e -> ((Integer) e) + 100);
        assertEquals("[100,201,102,103,204,105]", array.toJSONString());
    }

    @Test
    public void setCallback_array_negative() {
        int[] array = new int[] {100, 101, 102, 103, 104, 105};
        JSONPath.of("$[1,-2]").setCallback(array, e -> ((Integer) e) + 100);
        assertEquals("[100,201,102,103,204,105]", JSON.toJSONString(array));
    }

    @Test
    public void set_negative_out_of_range() {
        int[] array = new int[] {100, 101, 102};
        JSONPath.of("$[-4,1]").set(array, 999);
        assertEquals("[100,999,102]", JSON.toJSONString(array));

        JSONArray empty = new JSONArray();
        JSONPath.of("$[0,-1]").set(empty, 999);
        assertEquals("[]", empty.toJSONString());
    }

    @Test
    public void error_set() {
        JSONPath jsonPath = JSONPath.of("$[1,3]");

        assertThrows(
                JSONException.class,
                () -> jsonPath.set(JSONObject.of(), 1)
        );
    }

    @Test
    public void error_setCallback() {
        JSONPath jsonPath = JSONPath.of("$[1,3]");

        assertThrows(
                JSONException.class,
                () -> jsonPath.setCallback(JSONObject.of(), e -> ((Integer) e) + 1)
        );
    }

    @Test
    public void error_remove() {
        JSONPath jsonPath = JSONPath.of("$[1,3]");

        assertThrows(
                JSONException.class,
                () -> jsonPath.remove(JSONObject.of())
        );
    }
}

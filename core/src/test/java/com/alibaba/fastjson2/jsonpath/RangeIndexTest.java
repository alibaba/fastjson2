package com.alibaba.fastjson2.jsonpath;

import com.alibaba.fastjson2.*;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("jsonpath")
public class RangeIndexTest {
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
    public void setCallback_negative_list() {
        for (List<Integer> list : Arrays.asList(
                new ArrayList<>(Arrays.asList(100, 101, 102, 103, 104, 105)),
                new LinkedList<>(Arrays.asList(100, 101, 102, 103, 104, 105)),
                Arrays.asList(100, 101, 102, 103, 104, 105))) {
            JSONPath.of("$[-3:-1]").setCallback(list, (root, value) -> {
                assertSame(list, root);
                return ((Integer) value) + 1;
            });
            assertEquals(Arrays.asList(100, 101, 102, 104, 105, 105), list);

            JSONPath.of("$[-1:0]").setCallback(list, value -> ((Integer) value) + 10);
            assertEquals(Arrays.asList(100, 101, 102, 104, 105, 115), list);

            JSONPath.of("$[1:3]").setCallback(list, value -> ((Integer) value) + 10);
            assertEquals(Arrays.asList(100, 111, 112, 104, 105, 115), list);
        }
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

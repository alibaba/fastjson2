package com.alibaba.fastjson2.jsonpath;

import com.alibaba.fastjson2.*;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONPath;
import com.alibaba.fastjson2.JSONReader;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Tag("jsonpath")
public class RandomIndexTest {
    @Test
    public void testRandomIndex() {
        JSONArray array = JSONArray.of("1", "2", "3");
        JSONPath jsonPath = JSONPath.of("$[randomIndex()]");
        for (int i = 0; i < 100; ++i) {
            assertNotNull(
                    jsonPath.eval(array)
            );
        }
    }

    @Test
    public void testEvalRandomIndexObjectArray() {
        String[] colors = {"red", "green", "blue"};
        List<String> expected = Arrays.asList(colors);
        JSONPath path = JSONPath.of("$[randomIndex()]");
        for (int i = 0; i < 100; i++) {
            assertTrue(expected.contains(path.eval(colors)));
        }
    }

    @Test
    public void testEvalRandomIndexField() {
        JSONPath path = JSONPath.of("$.data[randomIndex()].name");
        Object value = path.eval("{\"data\": [{\"id\": 1, \"name\": \"a\"}, {\"id\": 2, \"name\": \"b\"}]}");
        assertNotNull(value);
    }

    @Test
    public void testExtractRandomIndex() {
        for (int i = 0; i < 50; i++) {
            JSONPath path = JSONPath.of("$.data[randomIndex()]");
            JSONReader reader = JSONReader.of("{\"data\": [{\"id\": 1, \"name\": \"a\"}, {\"id\": 2, \"name\": \"b\"}]}");
            Object value = path.extract(reader);
            System.out.println(value);
            assertNotNull(value);
        }
    }

    @Test
    public void testExtractRandomIndexField() {
        for (int i = 0; i < 50; i++) {
            JSONPath path = JSONPath.of("$.data[randomIndex()].name");
            JSONReader reader = JSONReader.of(
                    "{\"data\": [{\"id\": 1, \"name\": \"a\"}, {\"id\": 2, \"name\": \"b\"}]}");
            Object value = path.extract(reader);
            System.out.println(value);
            assertNotNull(value);
        }
    }

    @Test
    public void set() {
        JSONPath path = JSONPath.of("$.data[randomIndex()]");
        JSONObject root = JSONObject.of("data", JSONArray.of(1));
        path.setCallback(
                root,
                e -> ((int) e) + 1);
        assertEquals(2, root.getJSONArray("data").get(0));
    }

    @Test
    public void setError() {
        JSONPath path = JSONPath.of("$.data[randomIndex()]");
        JSONObject root = JSONObject.of("data", JSONObject.of());
        assertThrows(JSONException.class,
                () -> path.setCallback(
                        root,
                        e -> ((int) e) + 1));
    }
}

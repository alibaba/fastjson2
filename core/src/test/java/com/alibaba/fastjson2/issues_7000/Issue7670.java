package com.alibaba.fastjson2.issues_7000;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONPath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class Issue7670 {
    @Test
    public void test() {
        String jsonStr = "{\"classes\":[{\"className\":\"yuwen\"},{\"className\":\"shuxue\"}]}";
        Object object = JSON.parse(jsonStr);

        String path1 = "$.classes[?(@.className == 'yuwen')]";
        assertTrue(JSONPath.contains(object, path1));
        assertTrue(JSONPath.of(path1).contains(object));

        String path2 = "$.classes[?(@.className == 'shuxue')]";
        assertTrue(JSONPath.contains(object, path2));
        assertTrue(JSONPath.of(path2).contains(object));

        String path3 = "$.classes[?(@.className == 'yingyu')]";
        assertFalse(JSONPath.contains(object, path3));
        assertFalse(JSONPath.of(path3).contains(object));
    }

    @Test
    public void testGroupFilter() {
        Object object = JSON.parse("{\"classes\":[{\"className\":\"yuwen\"},{\"className\":\"shuxue\"}]}");

        String matched = "$.classes[?(@.className == 'yingyu' || @.className == 'yuwen')]";
        assertTrue(JSONPath.contains(object, matched));

        String matchedAnd = "$.classes[?(@.className == 'yuwen' && @.className != 'x')]";
        assertTrue(JSONPath.contains(object, matchedAnd));

        String unmatched = "$.classes[?(@.className == 'yingyu' || @.className == 'tiyu')]";
        assertFalse(JSONPath.contains(object, unmatched));

        String unmatchedAnd = "$.classes[?(@.className == 'yuwen' && @.className == 'shuxue')]";
        assertFalse(JSONPath.contains(object, unmatchedAnd));
    }

    @Test
    public void testExistsFilter() {
        Object object = JSON.parse("{\"classes\":[{\"className\":\"yuwen\"},{\"className\":\"shuxue\"}]}");

        assertTrue(JSONPath.contains(object, "$.classes[?(@.className)]"));
        assertFalse(JSONPath.contains(object, "$.classes[?(@.teacher)]"));
    }

    @Test
    public void testEmptyList() {
        Object object = JSON.parse("{\"classes\":[]}");

        assertFalse(JSONPath.contains(object, "$.classes[?(@.className == 'yuwen')]"));
        assertFalse(JSONPath.contains(object, "$.classes[?(@.className == 'yuwen' || @.className == 'shuxue')]"));
    }
}

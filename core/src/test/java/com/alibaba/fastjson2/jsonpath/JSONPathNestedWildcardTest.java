package com.alibaba.fastjson2.jsonpath;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONB;
import com.alibaba.fastjson2.JSONPath;
import com.alibaba.fastjson2.JSONReader;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class JSONPathNestedWildcardTest {
    @Test
    public void nestedObjectValues() {
        String json = "{\"one\":{\"a\":[{\"id\":1},{\"id\":2}],\"b\":[]},\"two\":{\"c\":[{\"id\":3}]}}";
        assertPath(json, "$.*.*.*", "[{\"id\":1},{\"id\":2},{\"id\":3}]");
        assertPath(json, "$.*.*", "[[{\"id\":1},{\"id\":2}],[],[{\"id\":3}]]");
        assertPath(json, "$.*.*[*]", "[{\"id\":1},{\"id\":2},{\"id\":3}]");
        assertPath(json, "$.*.*.*.id", "[1,2,3]");
    }

    @Test
    public void nestedArrays() {
        String json = "{\"a\":[[1],[2]],\"b\":[[3]]}";
        assertPath(json, "$.*.*", "[[1],[2],[3]]");
        assertPath(json, "$.*.*.*", "[1,2,3]");
    }

    private static void assertPath(String json, String path, String expected) {
        JSONPath jsonPath = JSONPath.of(path);
        Object object = JSON.parseObject(json);
        assertEquals(expected, JSON.toJSONString(JSONPath.eval(json, path)));
        assertEquals(expected, JSON.toJSONString(jsonPath.eval(object)));
        assertEquals(expected, JSON.toJSONString(jsonPath.extract(json)));
        try (JSONReader reader = JSONReader.ofJSONB(JSONB.toBytes(object))) {
            assertEquals(expected, JSON.toJSONString(jsonPath.extract(reader)));
        }
    }
}

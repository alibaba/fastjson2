package com.alibaba.fastjson2.jsonpath;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONB;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONPath;
import com.alibaba.fastjson2.JSONReader;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("jsonpath")
public class JSONPathJSONBWildcardTest {
    @Test
    public void rootArray() {
        assertExtraction("[1,null,[2,3],{\"id\":4}]", "$[*]");
        assertExtraction("[]", "$[*]");
    }

    @Test
    public void nestedArray() {
        assertExtraction("{\"items\":[1,null,[2,3],{\"id\":4}]}", "$.items[*]");
        assertExtraction("{\"items\":[]}", "$.items[*]");
    }

    @Test
    public void dotWildcard() {
        assertExtraction("[1,null,2]", "$.*");
        assertExtraction("{\"items\":[1,null,2]}", "$.items.*");
    }

    @Test
    public void followingSegment() {
        assertExtraction("[{\"id\":1},{\"id\":2}]", "$[*].id");
        assertExtraction("{\"items\":[{\"id\":1},{\"id\":2}]}", "$.items[*].id");
    }

    @Test
    public void nullRoot() {
        assertExtraction("null", "$[*]");
        assertExtraction("null", "$.*");
    }

    @Test
    public void nonArrayValue() {
        assertExtraction("{\"id\":1,\"name\":\"a\"}", "$.*");
        JSONPath jsonPath = JSONPath.of("$[*]");
        assertThrows(JSONException.class, () -> jsonPath.extract(JSONReader.ofJSONB(JSONB.toBytes(1))));
    }

    private static void assertExtraction(String json, String path) {
        JSONPath jsonPath = JSONPath.of(path);
        Object object = JSON.parse(json);
        Object expected = jsonPath.eval(object);
        assertEquals(expected, jsonPath.extract(json));
        assertEquals(expected, jsonPath.extract(JSONReader.ofJSONB(JSONB.toBytes(object))));
    }
}

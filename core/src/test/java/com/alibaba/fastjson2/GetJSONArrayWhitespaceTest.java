package com.alibaba.fastjson2;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GetJSONArrayWhitespaceTest {
    @Test
    void parseArrayAfterJsonWhitespace() {
        String value = " \t\r\n[1,2]";
        JSONArray expected = JSONArray.of(1, 2);
        assertEquals(expected, JSONObject.of("items", value).getJSONArray("items"));
        assertEquals(expected, JSONArray.of(value).getJSONArray(0));
    }

    @Test
    void preserveNonArrayStrings() {
        for (String value : new String[]{"  text  ", " \t", "text[1]"}) {
            JSONArray expected = JSONArray.of(value);
            assertEquals(expected, JSONObject.of("items", value).getJSONArray("items"));
            assertEquals(expected, JSONArray.of(value).getJSONArray(0));
        }
    }
}

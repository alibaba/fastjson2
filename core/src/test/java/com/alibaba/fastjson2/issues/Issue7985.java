package com.alibaba.fastjson2.issues;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class Issue7985 {
    @Test
    public void convertEnumMapFromJSONObject() {
        JSONObject object = JSON.parseObject("{\"data\":{\"statuses\":{\"DRAFT\":\"PUBLISHED\"}}}");
        Bean bean = object.getObject("data", Bean.class);

        assertEquals(Collections.singletonMap(Status.DRAFT, Status.PUBLISHED), bean.statuses);
    }

    public static class Bean {
        public Map<Status, Status> statuses;
    }

    public enum Status {
        DRAFT,
        PUBLISHED
    }
}

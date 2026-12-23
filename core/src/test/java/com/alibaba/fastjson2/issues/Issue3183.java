package com.alibaba.fastjson2.issues;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONReader;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class Issue3183 {
    public static class Bean {
        public Site[] sites;
    }

    public static class Site {
        public Integer siteId;
    }

    @Test
    public void testSmartMatch() {
        JSONObject data = JSON.parseObject("{\"sites\":[{\"siteID\":1},{\"siteID\":2}]}");
        Bean bean = JSONObject.of("data", data).getObject("data", Bean.class, JSONReader.Feature.SupportSmartMatch);
        assertEquals(1, bean.sites[0].siteId.intValue());
        assertEquals(2, bean.sites[1].siteId.intValue());
    }

    @Test
    public void testDefaultMatching() {
        JSONObject data = JSON.parseObject("{\"sites\":[{\"siteID\":1},{\"siteId\":2}]}");
        Bean bean = JSONObject.of("data", data).getObject("data", Bean.class);
        assertNull(bean.sites[0].siteId);
        assertEquals(2, bean.sites[1].siteId.intValue());
    }
}

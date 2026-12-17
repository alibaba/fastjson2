package com.alibaba.fastjson.issues_compatible;

import com.alibaba.fastjson.JSON;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public class Issue7978 {
    @Test
    public void emptyArrayForBeanFieldIsNull() {
        String body = "{\"detail\":[]}";
        assertNull(JSON.parseObject(body, Bean.class).detail);
        assertNull(JSON.parseObject(body).toJavaObject(Bean.class).detail);
    }

    @Test
    public void emptyArrayForContainerFieldsStaysEmpty() {
        String body = "{\"list\":[],\"set\":[],\"array\":[]}";
        Bean bean = JSON.parseObject(body).toJavaObject(Bean.class);
        assertEquals(0, bean.list.size());
        assertEquals(0, bean.set.size());
        assertEquals(0, bean.array.length);
    }

    public static class Bean {
        public Detail detail;
        public List<Detail> list;
        public Set<Detail> set;
        public Detail[] array;
    }

    public static class Detail {
        public Integer code;
    }
}

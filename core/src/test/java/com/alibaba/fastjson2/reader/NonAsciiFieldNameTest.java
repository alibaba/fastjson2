package com.alibaba.fastjson2.reader;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.annotation.JSONField;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("regression")
@Tag("reader")
public class NonAsciiFieldNameTest {
    @Test
    public void oneField() {
        String str = "{\"年龄\":7}";
        assertEquals(7, JSON.parseObject(str, One.class).age);
        assertEquals(7, JSON.parseObject(utf8(str), One.class).age);
        assertEquals(7, JSON.<One>parseObject(new ByteArrayInputStream(utf8(str)), One.class).age);
    }

    @Test
    public void twoFields() {
        String str = "{\"é\":1,\"商品名称\":\"x\"}";
        for (Two bean : new Two[]{JSON.parseObject(str, Two.class), JSON.parseObject(utf8(str), Two.class)}) {
            assertEquals(1, bean.e);
            assertEquals("x", bean.name);
        }
    }

    @Test
    public void mixedFields() {
        String str = "{\"id\":1,\"订单总数量\":2,\"price\":3,\"unknown\":4,\"größe\":5}";
        for (Mixed bean : new Mixed[]{JSON.parseObject(str, Mixed.class), JSON.parseObject(utf8(str), Mixed.class)}) {
            assertEquals(1, bean.id);
            assertEquals(2, bean.total);
            assertEquals(3, bean.price);
            assertEquals(5, bean.size);
        }
    }

    private static byte[] utf8(String str) {
        return str.getBytes(StandardCharsets.UTF_8);
    }

    public static class One {
        @JSONField(name = "年龄")
        public int age;
    }

    public static class Two {
        @JSONField(name = "é")
        public int e;
        @JSONField(name = "商品名称")
        public String name;
    }

    public static class Mixed {
        public int id;
        @JSONField(name = "订单总数量")
        public int total;
        public int price;
        @JSONField(name = "größe")
        public int size;
    }
}

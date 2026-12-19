package com.alibaba.fastjson2.issues_7000;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONB;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONReader;
import com.alibaba.fastjson2.JSONWriter;
import com.alibaba.fastjson2.reader.ObjectReaderProvider;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class Issue7969Test {
    public static class SideEffectBean {
        static volatile boolean instantiated;

        public SideEffectBean() {
            instantiated = true;
        }

        public int id = 7;
    }

    @Test
    public void testCopyNestedJSONObjectInJSONArray() {
        JSONObject root = new JSONObject();
        JSONObject row = new JSONObject();
        row.put("k", "v");
        root.put("outputList", new JSONArray(Collections.singletonList(row)));

        assertTrue(ObjectReaderProvider.SAFE_MODE);

        JSONObject copy = JSON.copy(root);
        assertEquals(root, copy);
        assertNotSame(root, copy);

        JSONArray copiedList = copy.getJSONArray("outputList");
        assertNotSame(root.getJSONArray("outputList"), copiedList);
        JSONObject copiedRow = copiedList.getJSONObject(0);
        assertNotSame(row, copiedRow);

        copiedRow.put("k", "changed");
        assertEquals("v", row.getString("k"));
    }

    @Test
    public void testCopyNestedJsonContainersDeepIsolation() {
        JSONObject nested = new JSONObject();
        nested.put("level", 2);
        nested.put("empty", null);

        JSONArray items = new JSONArray();
        items.add(JSONObject.of("id", 1));
        items.add(JSONArray.of(1, 2L, "x", false, null));
        items.add(null);
        nested.put("items", items);

        JSONObject root = new JSONObject();
        root.put("nullValue", null);
        root.put("text", "value");
        root.put("intValue", 1);
        root.put("longValue", 2L);
        root.put("decimalValue", new BigDecimal("1.20"));
        root.put("flag", true);
        root.put("nested", nested);
        root.put("topArray", JSONArray.of(
                JSONObject.of("k", "v"),
                JSONArray.of(JSONObject.of("deep", true))
        ));

        assertTrue(ObjectReaderProvider.SAFE_MODE);

        JSONObject copy = JSON.copy(root);
        assertEquals(root, copy);
        assertNotSame(root, copy);
        assertTrue(copy.containsKey("nullValue"));
        assertNull(copy.get("nullValue"));

        JSONObject nestedCopy = copy.getJSONObject("nested");
        assertNotSame(nested, nestedCopy);
        assertTrue(nestedCopy.containsKey("empty"));
        assertNull(nestedCopy.get("empty"));

        JSONArray itemsCopy = nestedCopy.getJSONArray("items");
        assertNotSame(items, itemsCopy);
        assertNull(itemsCopy.get(2));
        JSONObject firstCopy = itemsCopy.getJSONObject(0);
        assertNotSame(items.getJSONObject(0), firstCopy);
        JSONArray primitiveArrayCopy = itemsCopy.getJSONArray(1);
        assertNotSame(items.getJSONArray(1), primitiveArrayCopy);

        JSONArray topArrayCopy = copy.getJSONArray("topArray");
        assertNotSame(root.getJSONArray("topArray"), topArrayCopy);
        JSONArray deepArrayCopy = topArrayCopy.getJSONArray(1);
        assertNotSame(root.getJSONArray("topArray").getJSONArray(1), deepArrayCopy);
        assertNotSame(topArrayCopy.getJSONObject(0), deepArrayCopy.getJSONObject(0));

        firstCopy.put("id", 99);
        itemsCopy.getJSONArray(1).add("mutated");
        nestedCopy.put("level", 99);
        topArrayCopy.getJSONArray(1).getJSONObject(0).put("deep", false);

        assertEquals(1, items.getJSONObject(0).getIntValue("id"));
        assertEquals(5, items.getJSONArray(1).size());
        assertEquals(2, nested.getIntValue("level"));
        assertTrue(root.getJSONArray("topArray").getJSONArray(1).getJSONObject(0).getBooleanValue("deep"));
    }

    @Test
    public void testCopyJsonArrayDeepIsolation() {
        JSONObject first = JSONObject.of("k", 1);
        JSONArray nested = JSONArray.of(JSONObject.of("k", 2), null);
        JSONArray array = JSONArray.of(first, nested, null, "s", 5L);

        assertTrue(ObjectReaderProvider.SAFE_MODE);

        JSONArray copy = JSON.copy(array);
        assertEquals(array, copy);
        assertNotSame(array, copy);

        JSONObject firstCopy = copy.getJSONObject(0);
        JSONArray nestedCopy = copy.getJSONArray(1);
        assertNotSame(first, firstCopy);
        assertNotSame(nested, nestedCopy);
        assertNull(copy.get(2));
        assertNull(nestedCopy.get(1));

        firstCopy.put("k", 99);
        nestedCopy.getJSONObject(0).put("k", 99);
        assertEquals(1, first.getIntValue("k"));
        assertEquals(2, nested.getJSONObject(0).getIntValue("k"));
    }

    @Test
    public void testCopyJavaArraysDeepIsolation() {
        int[] ints = {1, 2};
        byte[] bytes = {3, 4};
        JSONObject object = JSONObject.of("k", 1);
        JSONObject[] objects = {object, null};
        JSONObject root = JSONObject.of("ints", ints, "bytes", bytes, "objects", objects);

        assertTrue(ObjectReaderProvider.SAFE_MODE);

        JSONObject copy = JSON.copy(root);
        int[] intsCopy = (int[]) copy.get("ints");
        byte[] bytesCopy = (byte[]) copy.get("bytes");
        JSONObject[] objectsCopy = (JSONObject[]) copy.get("objects");
        assertEquals(2, intsCopy.length);
        assertEquals(2, bytesCopy.length);
        assertNotSame(ints, intsCopy);
        assertNotSame(bytes, bytesCopy);
        assertNotSame(objects, objectsCopy);
        assertNotSame(object, objectsCopy[0]);
        assertNull(objectsCopy[1]);

        intsCopy[0] = 99;
        bytesCopy[0] = 99;
        objectsCopy[0].put("k", 99);
        assertEquals(1, ints[0]);
        assertEquals(3, bytes[0]);
        assertEquals(1, object.getIntValue("k"));
    }

    @Test
    public void testCopyCyclicJsonContainers() {
        JSONObject root = new JSONObject();
        JSONArray list = new JSONArray();
        root.put("self", root);
        root.put("list", list);
        list.add(root);

        assertTrue(ObjectReaderProvider.SAFE_MODE);

        JSONObject copy = JSON.copy(root);
        assertNotSame(root, copy);
        assertSame(copy, copy.get("self"));
        JSONArray listCopy = copy.getJSONArray("list");
        assertNotSame(list, listCopy);
        assertSame(copy, listCopy.get(0));

        copy.put("extra", 1);
        assertFalse(root.containsKey("extra"));
        listCopy.add("x");
        assertEquals(1, list.size());
    }

    @Test
    public void testNonJsonBeanKeepsSafeModeBehavior() {
        JSONObject direct = new JSONObject();
        direct.put("bean", new SideEffectBean());
        JSONObject nestedInArray = new JSONObject();
        nestedInArray.put("beans", JSONArray.of(new SideEffectBean()));
        SideEffectBean.instantiated = false;

        assertTrue(ObjectReaderProvider.SAFE_MODE);

        JSONObject copied = JSON.copy(direct);
        Object beanCopy = copied.get("bean");
        assertTrue(beanCopy instanceof JSONObject, "unexpected bean copy type: " + beanCopy.getClass());

        SideEffectBean.instantiated = false;
        assertThrows(JSONException.class, () -> JSON.copy(nestedInArray));
        assertFalse(SideEffectBean.instantiated);
    }

    @Test
    public void testExternalJsonbAutoTypeStillBlocked() {
        byte[] bytes = JSONB.toBytes(new SideEffectBean(), JSONWriter.Feature.WriteClassName);
        SideEffectBean.instantiated = false;

        assertTrue(ObjectReaderProvider.SAFE_MODE);

        assertThrows(JSONException.class, () -> JSONB.parseObject(
                bytes,
                Object.class,
                JSONReader.Feature.SupportAutoType,
                JSONReader.Feature.ErrorOnNotSupportAutoType
        ));
        assertFalse(SideEffectBean.instantiated);

        try (JSONReader reader = JSONReader.ofJSONB(bytes, JSONReader.Feature.SupportAutoType)) {
            assertThrows(JSONException.class, reader::readAny);
        }
        assertFalse(SideEffectBean.instantiated);
    }
}

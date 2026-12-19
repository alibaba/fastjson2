package com.alibaba.fastjson2;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class JSONCopyTest {
    public static class Bean {
        public int id = 7;
    }

    @Test
    public void testCopyNestedContainers() {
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

        JSONObject copy = (JSONObject) JSONCopy.copyPureJson(root);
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
        assertNotSame(items.getJSONArray(1), itemsCopy.getJSONArray(1));

        firstCopy.put("id", 99);
        itemsCopy.getJSONArray(1).add("mutated");
        nestedCopy.put("level", 99);
        assertEquals(1, items.getJSONObject(0).getIntValue("id"));
        assertEquals(5, items.getJSONArray(1).size());
        assertEquals(2, nested.getIntValue("level"));
    }

    @Test
    public void testCopyRootArray() {
        JSONObject first = JSONObject.of("k", 1);
        JSONArray nested = JSONArray.of(JSONObject.of("k", 2), null);
        JSONArray array = JSONArray.of(first, nested, null, "s", 5L);

        JSONArray copy = (JSONArray) JSONCopy.copyPureJson(array);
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
    public void testCopyPrimitiveArrays() {
        int[] ints = {1, 2};
        byte[] bytes = {3, 4};
        int[][] matrix = {{5, 6}, {7, 8}};
        JSONObject root = JSONObject.of("ints", ints, "bytes", bytes, "matrix", matrix);

        JSONObject copy = (JSONObject) JSONCopy.copyPureJson(root);
        int[] intsCopy = (int[]) copy.get("ints");
        byte[] bytesCopy = (byte[]) copy.get("bytes");
        int[][] matrixCopy = (int[][]) copy.get("matrix");
        assertNotSame(ints, intsCopy);
        assertNotSame(bytes, bytesCopy);
        assertNotSame(matrix, matrixCopy);
        assertNotSame(matrix[0], matrixCopy[0]);
        assertNotSame(matrix[1], matrixCopy[1]);

        intsCopy[0] = 99;
        bytesCopy[0] = 99;
        matrixCopy[0][0] = 99;
        assertEquals(1, ints[0]);
        assertEquals(3, bytes[0]);
        assertEquals(5, matrix[0][0]);
    }

    @Test
    public void testCopyReferenceArrays() {
        JSONObject object = JSONObject.of("k", 1);
        JSONObject[] objectArray = {object, null};
        Object[] mixedArray = {JSONObject.of("a", 2), new JSONArray(JSONArray.of(3)), null};
        JSONObject root = JSONObject.of("objects", objectArray, "mixed", mixedArray);

        JSONObject copy = (JSONObject) JSONCopy.copyPureJson(root);
        JSONObject[] objectArrayCopy = (JSONObject[]) copy.get("objects");
        Object[] mixedArrayCopy = (Object[]) copy.get("mixed");
        assertNotSame(objectArray, objectArrayCopy);
        assertNotSame(object, objectArrayCopy[0]);
        assertNull(objectArrayCopy[1]);
        assertNotSame(mixedArray, mixedArrayCopy);
        assertNotSame(mixedArray[0], mixedArrayCopy[0]);
        assertNotSame(mixedArray[1], mixedArrayCopy[1]);
        assertNull(mixedArrayCopy[2]);

        objectArrayCopy[0].put("k", 99);
        ((JSONObject) mixedArrayCopy[0]).put("a", 99);
        ((JSONArray) mixedArrayCopy[1]).add(4);
        assertEquals(1, object.getIntValue("k"));
        assertEquals(2, ((JSONObject) mixedArray[0]).getIntValue("a"));
        assertEquals(1, ((JSONArray) mixedArray[1]).size());
    }

    @Test
    public void testNonPureValuesReturnNull() {
        assertNull(JSONCopy.copyPureJson(new Bean()));
        assertNull(JSONCopy.copyPureJson(JSONObject.of("bean", new Bean())));
        assertNull(JSONCopy.copyPureJson(JSONObject.of("beans", new Bean[]{new Bean()})));
        assertNull(JSONCopy.copyPureJson(new Object[]{JSONObject.of("k", 1), new Bean()}));
    }

    @Test
    public void testCopyCycles() {
        JSONObject root = new JSONObject();
        JSONArray list = new JSONArray();
        root.put("self", root);
        root.put("list", list);
        list.add(root);

        JSONObject copy = (JSONObject) JSONCopy.copyPureJson(root);
        assertNotSame(root, copy);
        assertSame(copy, copy.get("self"));
        JSONArray listCopy = copy.getJSONArray("list");
        assertNotSame(list, listCopy);
        assertSame(copy, listCopy.get(0));

        copy.put("extra", 1);
        assertFalse(root.containsKey("extra"));
        listCopy.add("x");
        assertEquals(1, list.size());

        JSONArray selfArray = new JSONArray();
        selfArray.add(selfArray);
        JSONArray selfArrayCopy = (JSONArray) JSONCopy.copyPureJson(selfArray);
        assertNotSame(selfArray, selfArrayCopy);
        assertSame(selfArrayCopy, selfArrayCopy.get(0));
    }
}

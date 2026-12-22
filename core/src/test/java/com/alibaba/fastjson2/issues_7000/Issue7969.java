package com.alibaba.fastjson2.issues_7000;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class Issue7969 {
    @Test
    public void testCopyNestedJSONObjectInJSONArray() {
        JSONObject root = new JSONObject();
        JSONObject row = new JSONObject();
        row.put("k", "v");
        root.put("outputList", new JSONArray(Collections.singletonList(row)));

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

        JSONArray items = new JSONArray();
        items.add(JSONObject.of("id", 1));
        items.add(JSONArray.of(1, 2L, "x", false, null));
        items.add(null);
        nested.put("items", items);

        JSONObject root = new JSONObject();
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

        JSONObject copy = JSON.copy(root);
        assertEquals(root, copy);
        assertNotSame(root, copy);

        JSONObject nestedCopy = copy.getJSONObject("nested");
        assertNotSame(nested, nestedCopy);
        JSONArray itemsCopy = nestedCopy.getJSONArray("items");
        assertNotSame(items, itemsCopy);
        JSONObject firstCopy = itemsCopy.getJSONObject(0);
        assertNotSame(items.getJSONObject(0), firstCopy);
        JSONArray topArrayCopy = copy.getJSONArray("topArray");
        assertNotSame(root.getJSONArray("topArray"), topArrayCopy);
        JSONArray deepArrayCopy = topArrayCopy.getJSONArray(1);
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
    public void testCopyJavaArrayDeepIsolation() {
        int[] ints = {1, 2};
        byte[] bytes = {3, 4};
        JSONObject root = JSONObject.of("ints", ints, "bytes", bytes);

        JSONObject copy = JSON.copy(root);
        int[] intsCopy = (int[]) copy.get("ints");
        byte[] bytesCopy = (byte[]) copy.get("bytes");
        assertEquals(2, intsCopy.length);
        assertEquals(2, bytesCopy.length);
        assertNotSame(ints, intsCopy);
        assertNotSame(bytes, bytesCopy);

        intsCopy[0] = 99;
        bytesCopy[0] = 99;
        assertEquals(1, ints[0]);
        assertEquals(3, bytes[0]);
    }
}

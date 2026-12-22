package com.alibaba.fastjson2;

import java.lang.reflect.Array;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Copies pure JSON container trees (JSONObject, JSONArray, scalar values and arrays)
 * without serializing through JSONB, so safe mode does not deny the library's own types.
 * Returns {@code null} from {@link #copyPureJson(Object)} when any value is not a pure JSON value,
 * leaving that object to the regular JSONB round trip. Never resolves or loads arbitrary classes.
 */
final class JSONCopy {
    private static final Object NOT_JSON = new Object();

    private JSONCopy() {
    }

    static Object copyPureJson(Object object) {
        Object copy = copyValue(object, new IdentityHashMap<>());
        return copy == NOT_JSON ? null : copy;
    }

    private static Object copyValue(Object value, IdentityHashMap<Object, Object> copies) {
        if (value == null
                || value instanceof String
                || value instanceof Boolean
                || value instanceof Character
                || value instanceof Byte
                || value instanceof Short
                || value instanceof Integer
                || value instanceof Long
                || value instanceof Float
                || value instanceof Double
                || value instanceof BigInteger
                || value instanceof BigDecimal) {
            return value;
        }

        Object existing = copies.get(value);
        if (existing != null) {
            return existing;
        }

        Class<?> valueClass = value.getClass();
        if (valueClass == JSONObject.class) {
            JSONObject source = (JSONObject) value;
            JSONObject copy = new JSONObject(source.size(), 1F);
            copies.put(value, copy);
            for (Map.Entry<String, Object> entry : source.entrySet()) {
                Object copied = copyValue(entry.getValue(), copies);
                if (copied == NOT_JSON) {
                    return NOT_JSON;
                }
                copy.put(entry.getKey(), copied);
            }
            return copy;
        }

        if (valueClass == JSONArray.class) {
            JSONArray source = (JSONArray) value;
            JSONArray copy = new JSONArray(source.size());
            copies.put(value, copy);
            for (Object item : source) {
                Object copied = copyValue(item, copies);
                if (copied == NOT_JSON) {
                    return NOT_JSON;
                }
                copy.add(copied);
            }
            return copy;
        }

        if (valueClass.isArray()) {
            int length = Array.getLength(value);
            Class<?> componentType = valueClass.getComponentType();
            Object copy = Array.newInstance(componentType, length);
            copies.put(value, copy);
            if (componentType.isPrimitive()) {
                System.arraycopy(value, 0, copy, 0, length);
                return copy;
            }
            for (int i = 0; i < length; i++) {
                Object copied = copyValue(Array.get(value, i), copies);
                if (copied == NOT_JSON) {
                    return NOT_JSON;
                }
                Array.set(copy, i, copied);
            }
            return copy;
        }

        return NOT_JSON;
    }
}

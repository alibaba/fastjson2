package com.alibaba.fastjson2.util;

import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.nio.ByteOrder;

public class JDKUtils {
    /** @deprecated Android does not expose this field. Kept for binary compatibility. */
    @Deprecated
    public static final long FIELD_DECIMAL_INT_COMPACT_OFFSET = -1;
    public static final boolean BIG_ENDIAN = ByteOrder.nativeOrder() == ByteOrder.BIG_ENDIAN;
    public static final Unsafe UNSAFE;
    public static final long ARRAY_BYTE_BASE_OFFSET;
    public static final long ARRAY_CHAR_BASE_OFFSET;
    public static final int ANDROID_SDK_INT;
    public static final boolean GRAAL = false;

    static {
        Unsafe unsafe = null;
        try {
            Field theUnsafeField = null;
            for (Field field : Unsafe.class.getDeclaredFields()) {
                String fieldName = field.getName();
                if (fieldName.equals("theUnsafe") || fieldName.equals("THE_ONE")) {
                    theUnsafeField = field;
                    break;
                }
            }

            if (theUnsafeField != null) {
                theUnsafeField.setAccessible(true);
                unsafe = (Unsafe) theUnsafeField.get(null);
            }
        } catch (Throwable ignored) {
            // ignored
        }
        UNSAFE = unsafe;

        int arrayByteBaseOffset = -1;
        int arrayCharBaseOffset = -1;
        if (unsafe != null) {
            arrayByteBaseOffset = unsafe.arrayBaseOffset(byte[].class);
            arrayCharBaseOffset = unsafe.arrayBaseOffset(char[].class);
        }
        ARRAY_BYTE_BASE_OFFSET = arrayByteBaseOffset;
        ARRAY_CHAR_BASE_OFFSET = arrayCharBaseOffset;

        int android_sdk_int = -1;
        try {
            android_sdk_int = Class.forName("android.os.Build$VERSION")
                    .getField("SDK_INT")
                    .getInt(null);
        } catch (Throwable ignored) {
            // ignored
        }
        ANDROID_SDK_INT = android_sdk_int;
    }
}

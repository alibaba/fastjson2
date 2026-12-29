package com.alibaba.fastjson2.util;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("util")
public class StringUtilsTest {
    @Test
    public void writeEscapesAtOffset() {
        String expected = "[\\\\\\n\\r\\f\\b\\t\\u00ab\\uABCD]";
        byte[] bytes = new byte[expected.length()];
        char[] chars = new char[expected.length()];
        bytes[0] = '[';
        chars[0] = '[';
        bytes[bytes.length - 1] = ']';
        chars[chars.length - 1] = ']';

        int off = 1;
        for (char c : new char[]{'\\', '\n', '\r', '\f', '\b', '\t'}) {
            StringUtils.writeEscapedChar(bytes, off, c);
            StringUtils.writeEscapedChar(chars, off, c);
            off += 2;
        }
        StringUtils.writeU4Hex2(bytes, off, 0xab);
        StringUtils.writeU4Hex2(chars, off, 0xab);
        StringUtils.writeU4HexU(bytes, off + 6, 0xabcd);
        StringUtils.writeU4HexU(chars, off + 6, 0xabcd);

        assertEquals(expected, new String(bytes, StandardCharsets.US_ASCII));
        assertEquals(expected, new String(chars));
    }
}

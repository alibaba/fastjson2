package com.alibaba.fastjson2;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("regression")
public class Utf8ShortestFormTest {
    // The hand written 2 and 3 byte UTF-8 decoders in JSONReaderUTF8 combined the payload
    // bits without a shortest form check, so a non-shortest (overlong) sequence decoded to
    // the character it encodes instead of being rejected: C1 80 became '@', C0 AF and
    // E0 80 AF became '/'. Anything that inspects the request bytes (proxy rule, pre-parse
    // scan, audit log of the raw body) sees the two byte sequence while the application
    // gets the ASCII character back. The 4 byte path in the same file already had the check.
    //
    // 3 byte sequences in the surrogate range (ED A0 80 and friends) have no UTF-8
    // encoding either, and produced an unpaired surrogate that JSONWriterUTF8 then wrote
    // back out as '?'.

    static byte[] bytes(Object... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (Object part : parts) {
            if (part instanceof String) {
                for (byte b : ((String) part).getBytes(StandardCharsets.ISO_8859_1)) {
                    out.write(b);
                }
            } else {
                out.write((Integer) part);
            }
        }
        return out.toByteArray();
    }

    public static class Bean {
        public Object a;
    }

    // C1 80 is the overlong form of '@', C0 AF and E0 80 AF of '/', ED A0 80 encodes U+D800
    private static final Object[] OVERLONG_2 = {0xC1, 0x80};
    private static final Object[] OVERLONG_3 = {0xE0, 0x80, 0xAF};
    private static final Object[] SURROGATE_3 = {0xED, 0xA0, 0x80};

    @Test
    public void validUtf8StillDecodes() {
        // 2 byte, 3 byte and 4 byte sequences, through JSONReaderUTF8.readString()
        assertEquals("\u00e9", JSON.parseObject("{\"a\":\"\u00e9\"}".getBytes(StandardCharsets.UTF_8)).getString("a"));
        assertEquals("\u4e2d\u6587", JSON.parseObject("{\"a\":\"\u4e2d\u6587\"}".getBytes(StandardCharsets.UTF_8)).getString("a"));
        assertEquals("\uD83D\uDE00", JSON.parseObject("{\"a\":\"\uD83D\uDE00\"}".getBytes(StandardCharsets.UTF_8)).getString("a"));
        // escaped value, so readString() takes its escape branch
        assertEquals("\u4e2dA", JSON.parseObject("{\"a\":\"\u4e2d\\u0041\"}".getBytes(StandardCharsets.UTF_8)).getString("a"));
        // escaped name, so getString() decodes it
        assertEquals("\u4e2dA", JSON.parseObject("{\"\u4e2d\\u0041\":1}".getBytes(StandardCharsets.UTF_8)).keySet().iterator().next());
        // name with a non-ASCII char under SupportSmartMatch, so getNameHashCodeLCase() decodes it
        assertEquals(1, JSON.parseObject(
                "{\"\u4e2d\":1}".getBytes(StandardCharsets.UTF_8),
                JSONObject.class,
                JSONReader.Feature.SupportSmartMatch).getIntValue("\u4e2d"));
        // JSONPath goes through readString(ValueConsumer, boolean)
        assertEquals("\u4e2d", JSONPath.of("$.a").extract(
                JSONReader.of("{\"a\":\"\u4e2d\"}".getBytes(StandardCharsets.UTF_8))));
        // quoted value read into an Object field goes through readString0()
        assertEquals("\u4e2d", JSON.parseObject("{\"a\":\"\u4e2d\"}".getBytes(StandardCharsets.UTF_8), Bean.class).a);
        assertEquals("\u4e2d", ((JSONObject) JSON.parseObject(
                new ByteArrayInputStream("{\"a\":\"\u4e2d\"}".getBytes(StandardCharsets.UTF_8)), JSONObject.class)).getString("a"));
    }

    @Test
    public void readStringRejectsMalformed() {
        for (Object[] seq : new Object[][]{OVERLONG_2, OVERLONG_3, SURROGATE_3}) {
            byte[] json = bytes("{\"a\":\"", seq[0], seq[1], seq.length > 2 ? seq[2] : "", "\"}");
            assertThrows(JSONException.class, () -> JSON.parseObject(json));
            assertThrows(JSONException.class, () -> JSON.parseObject(json, Bean.class));
            assertThrows(JSONException.class, () -> JSONPath.of("$.a").extract(JSONReader.of(json)));
            assertThrows(JSONException.class, () -> JSON.parseObject(new ByteArrayInputStream(json), JSONObject.class));
        }
    }

    @Test
    public void escapedStringRejectsMalformed() {
        // the escape forces the char[] copy loop in readString()
        byte[] json = bytes("{\"a\":\"", 0xC0, 0xAF, "\\u0041\"}");
        assertThrows(JSONException.class, () -> JSON.parseObject(json));
    }

    @Test
    public void fieldNameRejectsMalformed() {
        // escaped name, decoded by getString(): "<C1 80>typ\u0065" would arrive as "@type"
        byte[] escapedName = bytes("{\"", 0xC1, 0x80, "typ\\u0065\":1}");
        assertThrows(JSONException.class, () -> JSON.parseObject(escapedName));

        // getNameHashCodeLCase(), reached through SupportSmartMatch
        byte[] name = bytes("{\"", 0xC1, 0xAE, "ame\":\"x\"}");
        assertThrows(JSONException.class, () -> JSON.parseObject(name, Bean.class, JSONReader.Feature.SupportSmartMatch));
    }
}

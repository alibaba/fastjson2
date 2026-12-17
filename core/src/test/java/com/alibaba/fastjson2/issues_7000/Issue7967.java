package com.alibaba.fastjson2.issues_7000;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONFactory;
import com.alibaba.fastjson2.JSONReader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class Issue7967 {
    public static class ClusterMessage {
        public IntelligenceMessage message;
    }

    public static class IntelligenceMessage {
        public byte[] payload;
        public ChannelMessage payloadObject;
    }

    public static class ChannelMessage {
        public PayloadMessage bizContent;
    }

    public static class PayloadMessage {
        public String bizContent;
    }

    public static class Msg {
        public byte[] body;
        public String tag;
    }

    public static class MultiMsg {
        public byte[] b1;
        public String s1;
        public byte[] b2;
        public String s2;
        public byte[] b3;
    }

    @Test
    public void testIssue7967() {
        String expectedPayload = "{\"bizContent\":{\"bizContent\":\"{\\\"action\\\":\\\"testAction\\\",\\\"order_id\\\":123123123123}\"}}";
        String expectedBizContent = "{\"action\":\"testAction\",\"order_id\":123123123123}";
        String json = "{\"message\":{"
                + "\"payload\":\"eyJiaXpDb250ZW50Ijp7ImJpekNvbnRlbnQiOiJ7XCJhY3Rpb25cIjpcInRlc3RBY3Rpb25cIixcIm9yZGVyX2lkXCI6MTIzMTIzMTIzMTIzfSJ9fQ==\","
                + "\"payloadObject\":{\"bizContent\":{\"bizContent\":\"{\\\"action\\\":\\\"testAction\\\",\\\"order_id\\\":123123123123}\"}}"
                + "}}";

        // UTF-8 byte[] (ASCII fast path -> JSONReaderASCII)
        ClusterMessage fromBytes = JSON.parseObject(
                json.getBytes(StandardCharsets.UTF_8),
                ClusterMessage.class,
                JSONReader.Feature.Base64StringAsByteArray);
        assertNotNull(fromBytes);
        assertEquals(expectedPayload, new String(fromBytes.message.payload, StandardCharsets.UTF_8));
        assertEquals(expectedBizContent, fromBytes.message.payloadObject.bizContent.bizContent);

        // String (Latin1 -> JSONReaderASCII on JDK 9+)
        ClusterMessage fromString = JSON.parseObject(
                json,
                ClusterMessage.class,
                JSONReader.Feature.Base64StringAsByteArray);
        assertEquals(expectedPayload, new String(fromString.message.payload, StandardCharsets.UTF_8));
        assertEquals(expectedBizContent, fromString.message.payloadObject.bizContent.bizContent);

        // char[] (JSONReaderUTF16)
        ClusterMessage fromChars = JSON.parseObject(
                json.toCharArray(),
                ClusterMessage.class,
                JSONReader.Feature.Base64StringAsByteArray);
        assertEquals(expectedPayload, new String(fromChars.message.payload, StandardCharsets.UTF_8));
        assertEquals(expectedBizContent, fromChars.message.payloadObject.bizContent.bizContent);
    }

    @Test
    public void testFieldOrderWithUnicodeEscape() {
        String tag = "\"tag\":\"a\\u0001b\"";
        String body = "\"body\":\"AQID\"";
        byte[] expectedBody = new byte[]{1, 2, 3};
        String expectedTag = "a\u0001b";

        for (String json : new String[]{"{" + tag + "," + body + "}", "{" + body + "," + tag + "}"}) {
            Msg fromBytes = JSON.parseObject(
                    json.getBytes(StandardCharsets.UTF_8),
                    Msg.class,
                    JSONReader.Feature.Base64StringAsByteArray);
            assertArrayEquals(expectedBody, fromBytes.body);
            assertEquals(expectedTag, fromBytes.tag);

            Msg fromString = JSON.parseObject(json, Msg.class, JSONReader.Feature.Base64StringAsByteArray);
            assertArrayEquals(expectedBody, fromString.body);
            assertEquals(expectedTag, fromString.tag);
        }
    }

    @Test
    public void testNonAsciiUtf8WithTrailingEscape() {
        String json = "{\"body\":\"AQID\",\"tag\":\"中文\\\"转义\\\"\"}";
        byte[] utf8 = json.getBytes(StandardCharsets.UTF_8);

        // Non-ASCII bytes select JSONReaderUTF8 directly (not JSONReaderASCII)
        Msg fromBytes = JSON.parseObject(utf8, Msg.class, JSONReader.Feature.Base64StringAsByteArray);
        assertArrayEquals(new byte[]{1, 2, 3}, fromBytes.body);
        assertEquals("中文\"转义\"", fromBytes.tag);

        Msg fromString = JSON.parseObject(json, Msg.class, JSONReader.Feature.Base64StringAsByteArray);
        assertArrayEquals(new byte[]{1, 2, 3}, fromString.body);
        assertEquals("中文\"转义\"", fromString.tag);
    }

    @Test
    public void testInterleavedBase64AndEscapedStrings() {
        String json = "{\"b1\":\"AQID\",\"s1\":\"a\\\"b\",\"b2\":\"BAUG\",\"s2\":\"c\\u0001d\",\"b3\":\"BwgJ\"}";
        for (MultiMsg msg : new MultiMsg[]{
                JSON.parseObject(json.getBytes(StandardCharsets.UTF_8), MultiMsg.class, JSONReader.Feature.Base64StringAsByteArray),
                JSON.parseObject(json, MultiMsg.class, JSONReader.Feature.Base64StringAsByteArray)
        }) {
            assertArrayEquals(new byte[]{1, 2, 3}, msg.b1);
            assertEquals("a\"b", msg.s1);
            assertArrayEquals(new byte[]{4, 5, 6}, msg.b2);
            assertEquals("c\u0001d", msg.s2);
            assertArrayEquals(new byte[]{7, 8, 9}, msg.b3);
        }
    }

    @Test
    public void testEmptyBase64WithTrailingEscape() {
        String json = "{\"body\":\"\",\"tag\":\"a\\\"b\"}";
        Msg msg = JSON.parseObject(
                json.getBytes(StandardCharsets.UTF_8),
                Msg.class,
                JSONReader.Feature.Base64StringAsByteArray);
        assertArrayEquals(new byte[0], msg.body);
        assertEquals("a\"b", msg.tag);
    }

    @Test
    public void testSingleQuoteWithTrailingEscape() {
        String json = "{'body':'AQID','tag':'a\\'b'}";
        Msg msg = JSON.parseObject(
                json.getBytes(StandardCharsets.UTF_8),
                Msg.class,
                JSONReader.Feature.Base64StringAsByteArray);
        assertArrayEquals(new byte[]{1, 2, 3}, msg.body);
        assertEquals("a'b", msg.tag);
    }

    @Test
    public void testWindowedUtf8Slice() {
        String prefix = "junk\\prefix";
        String slice = "{\"body\":\"AQID\",\"tag\":\"x\\\"y\"}";
        String suffix = "trailing\\escape";
        byte[] all = (prefix + slice + suffix).getBytes(StandardCharsets.UTF_8);
        int off = prefix.getBytes(StandardCharsets.UTF_8).length;
        int len = slice.getBytes(StandardCharsets.UTF_8).length;

        JSONReader.Context ctx = JSONFactory.createReadContext(JSONReader.Feature.Base64StringAsByteArray);
        try (JSONReader reader = JSONReader.of(all, off, len, ctx)) {
            Msg msg = reader.read(Msg.class);
            assertArrayEquals(new byte[]{1, 2, 3}, msg.body);
            assertEquals("x\"y", msg.tag);
        }
    }

    @Test
    public void testEscapedValidBase64Characters() {
        byte[] expectedSlash = Base64.getDecoder().decode("/9j/");
        String jsonEscapedSlash = "{\"body\":\"\\/9j\\/\",\"tag\":\"a\\\"b\"}";
        for (Msg msg : new Msg[]{
                JSON.parseObject(jsonEscapedSlash.getBytes(StandardCharsets.UTF_8), Msg.class, JSONReader.Feature.Base64StringAsByteArray),
                JSON.parseObject(jsonEscapedSlash, Msg.class, JSONReader.Feature.Base64StringAsByteArray),
                JSON.parseObject(jsonEscapedSlash.toCharArray(), Msg.class, JSONReader.Feature.Base64StringAsByteArray)
        }) {
            assertArrayEquals(expectedSlash, msg.body);
            assertEquals("a\"b", msg.tag);
        }

        String jsonEscapedSlashNonAscii = "{\"body\":\"\\/9j\\/\",\"tag\":\"中文\\\"b\"}";
        Msg nonAscii = JSON.parseObject(
                jsonEscapedSlashNonAscii.getBytes(StandardCharsets.UTF_8),
                Msg.class,
                JSONReader.Feature.Base64StringAsByteArray);
        assertArrayEquals(expectedSlash, nonAscii.body);
        assertEquals("中文\"b", nonAscii.tag);

        byte[] expectedUnicode = Base64.getDecoder().decode("AQ/D");
        String jsonUnicode = "{\"body\":\"AQ\\u002fD\",\"tag\":\"x\\\\y\"}";
        Msg unicodeMsg = JSON.parseObject(
                jsonUnicode.getBytes(StandardCharsets.UTF_8),
                Msg.class,
                JSONReader.Feature.Base64StringAsByteArray);
        assertArrayEquals(expectedUnicode, unicodeMsg.body);
        assertEquals("x\\y", unicodeMsg.tag);

        String jsonDataUriEscaped = "{\"body\":\"data:image\\/jpeg;base64,\\/9j\\/\",\"tag\":\"a\\\"b\"}";
        Msg dataUriMsg = JSON.parseObject(
                jsonDataUriEscaped.getBytes(StandardCharsets.UTF_8),
                Msg.class,
                JSONReader.Feature.Base64StringAsByteArray);
        assertArrayEquals(expectedSlash, dataUriMsg.body);
        assertEquals("a\"b", dataUriMsg.tag);
    }

    @Test
    public void testEscapedWhitespaceWithTrimAndEmptyStringAsNull() {
        String json = "{\"body\":\"\\u0020\",\"tag\":\"a\\\"b\"}";
        for (Msg msg : new Msg[]{
                JSON.parseObject(
                        json.getBytes(StandardCharsets.UTF_8),
                        Msg.class,
                        JSONReader.Feature.Base64StringAsByteArray,
                        JSONReader.Feature.TrimString,
                        JSONReader.Feature.EmptyStringAsNull),
                JSON.parseObject(
                        json,
                        Msg.class,
                        JSONReader.Feature.Base64StringAsByteArray,
                        JSONReader.Feature.TrimString,
                        JSONReader.Feature.EmptyStringAsNull),
                JSON.parseObject(
                        json.toCharArray(),
                        Msg.class,
                        JSONReader.Feature.Base64StringAsByteArray,
                        JSONReader.Feature.TrimString,
                        JSONReader.Feature.EmptyStringAsNull)
        }) {
            assertNull(msg.body);
            assertEquals("a\"b", msg.tag);
        }
    }

    @Test
    public void testInvalidBase64AndTruncatedEscapesStillRejected() {
        // Escaped backslash, quote, newline inside base64 string decode to illegal base64 chars
        for (String json : new String[]{
                "{\"body\":\"AQ\\\\ID\"}",
                "{\"body\":\"AQ\\\"ID\"}",
                "{\"body\":\"AQ\\nID\"}",
                "{\"body\":\"AQ\\\\\"}"
        }) {
            assertInvalidBase64Rejected(() -> JSON.parseObject(
                    json.getBytes(StandardCharsets.UTF_8),
                    Msg.class,
                    JSONReader.Feature.Base64StringAsByteArray));
            assertInvalidBase64Rejected(() -> JSON.parseObject(
                    json.toCharArray(),
                    Msg.class,
                    JSONReader.Feature.Base64StringAsByteArray));
        }

        // Unterminated strings with trailing escape must throw JSONException
        for (String json : new String[]{
                "{\"body\":\"AQ\\\"",
                "{\"body\":\"AQ\\\\"
        }) {
            assertThrows(JSONException.class, () -> JSON.parseObject(
                    json.getBytes(StandardCharsets.UTF_8),
                    Msg.class,
                    JSONReader.Feature.Base64StringAsByteArray));
        }
    }

    private static void assertInvalidBase64Rejected(Executable executable) {
        RuntimeException ex = assertThrows(RuntimeException.class, executable);
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof IllegalArgumentException) {
                return;
            }
        }
        throw new AssertionError("expected IllegalArgumentException in cause chain", ex);
    }
}

package com.alibaba.fastjson2.stream;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringReader;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("stream")
public class JSONStreamReaderTest1 {
    @Test
    public void testUTF8() throws Exception {
        String str = "[101,102,103]\n[201,202,203]";
        byte[] bytes = str.getBytes();
        ByteArrayInputStream in = new ByteArrayInputStream(bytes);
        JSONStreamReader reader = JSONStreamReader.of(in, Long.class, String.class, BigDecimal.class);

        List obj1 = (List) reader.readLineObject();
        assertEquals(101L, obj1.get(0));
        assertEquals("102", obj1.get(1));
        assertEquals(BigDecimal.valueOf(103), obj1.get(2));

        List obj2 = (List) reader.readLineObject();
        assertEquals(201L, obj2.get(0));
        assertEquals("202", obj2.get(1));
        assertEquals(BigDecimal.valueOf(203), obj2.get(2));
    }

    @Test
    public void testUTF8_1() throws Exception {
        String str = "[101,102,103]\n[201,202,203]";
        Charset charset = StandardCharsets.UTF_8;
        byte[] bytes = str.getBytes(charset);
        ByteArrayInputStream in = new ByteArrayInputStream(bytes);
        JSONStreamReader reader = JSONStreamReader.of(in, charset);

        List obj1 = (List) reader.readLineObject();
        assertEquals("[101,102,103]", JSON.toJSONString(obj1));

        List obj2 = (List) reader.readLineObject();
        assertEquals("[201,202,203]", JSON.toJSONString(obj2));
    }

    @Test
    public void testUTF8_1Generic() throws Exception {
        String str = "[101,102,103]\n[201,202,203]";
        Charset charset = StandardCharsets.UTF_8;
        byte[] bytes = str.getBytes(charset);
        ByteArrayInputStream in = new ByteArrayInputStream(bytes);
        JSONStreamReader<List> reader = JSONStreamReader.of(in, charset);

        List list1 = reader.readLineObject();
        assertEquals("[101,102,103]", JSON.toJSONString(list1));

        List list2 = reader.readLineObject();
        assertEquals("[201,202,203]", JSON.toJSONString(list2));
    }

    @Test
    public void testUTF16() throws Exception {
        String str = "[101,102,103]\n[201,202,203]";
        Charset charset = StandardCharsets.UTF_16;
        byte[] bytes = str.getBytes(charset);
        ByteArrayInputStream in = new ByteArrayInputStream(bytes);
        JSONStreamReader reader = JSONStreamReader.of(in, charset, Long.class, String.class, BigDecimal.class);

        List obj1 = (List) reader.readLineObject();
        assertEquals(101L, obj1.get(0));
        assertEquals("102", obj1.get(1));
        assertEquals(BigDecimal.valueOf(103), obj1.get(2));

        List obj2 = (List) reader.readLineObject();
        assertEquals(201L, obj2.get(0));
        assertEquals("202", obj2.get(1));
        assertEquals(BigDecimal.valueOf(203), obj2.get(2));
    }

    @Test
    public void testUTF16_1() throws Exception {
        String str = "[101,102,103]\n[201,202,203]";
        Charset charset = StandardCharsets.UTF_16;
        byte[] bytes = str.getBytes(charset);
        ByteArrayInputStream in = new ByteArrayInputStream(bytes);
        JSONStreamReader reader = JSONStreamReader.of(in, charset);

        List obj1 = (List) reader.readLineObject();
        assertEquals("[101,102,103]", JSON.toJSONString(obj1));

        List obj2 = (List) reader.readLineObject();
        assertEquals("[201,202,203]", JSON.toJSONString(obj2));
    }

    @Test
    public void testUTF16_1Generic() throws Exception {
        String str = "[101,102,103]\n[201,202,203]";
        Charset charset = StandardCharsets.UTF_16;
        byte[] bytes = str.getBytes(charset);
        ByteArrayInputStream in = new ByteArrayInputStream(bytes);
        JSONStreamReader<List> reader = JSONStreamReader.of(in, charset);

        List list1 = reader.readLineObject();
        assertEquals("[101,102,103]", JSON.toJSONString(list1));

        List list2 = reader.readLineObject();
        assertEquals("[201,202,203]", JSON.toJSONString(list2));
    }

    @Test
    public void testShortReads() {
        String input = "[12345]\r\n[67890]\n[101112]\r[42]";
        for (Charset charset : new Charset[]{StandardCharsets.UTF_8, StandardCharsets.UTF_16LE}) {
            String data = charset == StandardCharsets.UTF_8 ? "\uFEFF" + input : input;
            for (int chunk : new int[]{1, 2, 3, 4, 6, 8, 16}) {
                ByteArrayInputStream in = new ByteArrayInputStream(data.getBytes(charset)) {
                    @Override
                    public int read(byte[] b, int off, int len) {
                        return super.read(b, off, Math.min(len, chunk));
                    }

                    @Override
                    public int available() {
                        return 0; // Prevent InputStreamReader from combining short reads.
                    }
                };
                JSONStreamReader reader = JSONStreamReader.of(in, charset);
                assertEquals("[12345]", JSON.toJSONString(reader.readLineObject()));
                assertEquals("[67890]", JSON.toJSONString(reader.readLineObject()));
                assertEquals("[101112]", JSON.toJSONString(reader.readLineObject()));
                assertEquals("[42]", JSON.toJSONString(reader.readLineObject()));
                assertNull(reader.readLineObject());
            }
        }
    }

    @Test
    public void testNoProgressOnRefill() {
        ByteArrayInputStream bytes = new ByteArrayInputStream(new byte[]{'['}) {
            @Override
            public int read(byte[] b, int off, int len) {
                return available() == 0 ? 0 : super.read(b, off, len);
            }
        };
        StringReader chars = new StringReader("[") {
            @Override
            public int read(char[] b, int off, int len) throws IOException {
                return Math.max(0, super.read(b, off, len));
            }
        };
        JSONStreamReader utf8 = JSONStreamReader.of(bytes, StandardCharsets.UTF_8);
        JSONStreamReader utf16 = new JSONStreamReaderUTF16(chars, new Type[0]);
        for (JSONStreamReader reader : new JSONStreamReader[]{utf8, utf16}) {
            JSONException error = assertThrows(JSONException.class, reader::readLineObject);
            assertEquals("no progress reading JSON line", error.getCause().getMessage());
        }
    }

    @Test
    public void testIncompleteBOM() {
        byte[] bytes = {(byte) 0xEF, (byte) 0xBB};
        JSONStreamReader reader = JSONStreamReader.of(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8);
        assertThrows(JSONException.class, reader::readLineObject);
    }

    @Test
    public void testFullLineBuffer() {
        char[] chars = new char[StreamReader.SIZE_512K + 1];
        Arrays.fill(chars, 'a');
        chars[0] = chars[chars.length - 1] = '"';
        String input = new String(chars);
        for (Charset charset : new Charset[]{StandardCharsets.UTF_8, StandardCharsets.UTF_16LE}) {
            JSONStreamReader reader = JSONStreamReader.of(new ByteArrayInputStream(input.getBytes(charset)), charset);
            JSONException error = assertThrows(JSONException.class, reader::readLineObject);
            assertEquals("JSON line exceeds buffer size", error.getMessage());
        }
    }
}

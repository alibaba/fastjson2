package com.alibaba.fastjson2.issues_7900;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONFactory;
import com.alibaba.fastjson2.JSONReader;
import com.alibaba.fastjson2.JSONWriter;
import com.alibaba.fastjson2.TypeReference;
import com.alibaba.fastjson2.annotation.JSONField;
import com.alibaba.fastjson2.filter.ValueFilter;
import com.alibaba.fastjson2.reader.FieldReader;
import com.alibaba.fastjson2.reader.ObjectReaderCreator;
import com.alibaba.fastjson2.util.BeanUtils;
import com.alibaba.fastjson2.util.TypeUtils;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class Port2067FixesTest {
    public static class SampleTarget {
        public String name;

        public void touch(String arg) {
            this.name = arg;
        }
    }

    public static class FeatureHolder {
        @JSONField(serializeFeatures = JSONWriter.Feature.NotWriteEmptyArray)
        public Object failing = new Object() {
            public String getBad() {
                throw new RuntimeException("boom");
            }
        };
    }

    public static class Page {
        public List<String> list = Collections.emptyList();
    }

    public static class BaseSetter<T> {
        protected T value;

        public void setValue(T value) {
            this.value = value;
        }
    }

    public static class StringSetter
            extends BaseSetter<String> {
        @Override
        public void setValue(String value) {
            this.value = value;
        }
    }

    public static class SkipTarget {
        public int keep;
    }

    @Test
    public void testTruncatedNumberCommentFieldName_7914() {
        assertThrows(JSONException.class, () -> JSON.parse("1e"));
        assertThrows(JSONException.class, () -> JSON.parse("1e+"));
        assertThrows(JSONException.class, () -> JSON.parse("1e-"));
        assertThrows(JSONException.class, () -> JSON.parse("1e".getBytes(StandardCharsets.UTF_8)));
        assertThrows(JSONException.class, () -> JSON.parse("1e+".getBytes(StandardCharsets.UTF_8)));

        // Quoted numeric string keeps legacy coercion
        assertEquals(1.0d, JSON.parseObject("\"1e\"", Double.class));
        assertEquals(1.0d, JSON.parseObject("\"1e\"".getBytes(StandardCharsets.UTF_8), Double.class));

        // Truncated block comment ending with '*'
        assertThrows(JSONException.class, () -> JSON.parse("/*", JSONReader.Feature.AllowUnQuotedFieldNames));
        assertThrows(JSONException.class, () -> JSON.parse("/*a*"));
        assertThrows(JSONException.class, () -> JSON.parse("/*a*".getBytes(StandardCharsets.UTF_8)));

        // Truncated whitespace after field name / colon
        assertThrows(JSONException.class, () -> JSON.parseObject("{\"a\"   "));
        assertThrows(JSONException.class, () -> JSON.parseObject("{\"a\"   ".getBytes(StandardCharsets.UTF_8)));
        assertThrows(JSONException.class, () -> JSON.parseObject("{\"a\":   "));
        assertThrows(JSONException.class, () -> JSON.parseObject("{\"a\":   ".getBytes(StandardCharsets.UTF_8)));
        assertThrows(JSONException.class, () -> JSON.parseObject("{\"\\u4e2d\"   ".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    public void testReadBase64Null_8003() {
        try (JSONReader reader = JSONReader.of("null")) {
            assertNull(reader.readBase64());
        }
        try (JSONReader reader = JSONReader.of("null".getBytes(StandardCharsets.UTF_8))) {
            assertNull(reader.readBase64());
        }
    }

    @Test
    public void testMethodAndFieldAutoTypeCheck_7910() {
        String fieldJson = "{\"declaringClass\":\"com.sun.rowset.JdbcRowSetImpl\",\"name\":\"conn\"}";
        assertThrows(
                JSONException.class,
                () -> JSON.parseObject(fieldJson, Field.class, JSONReader.Feature.SupportClassForName)
        );

        String methodJson = "{\"declaringClass\":\"java.lang.ClassLoader\",\"name\":\"getParent\",\"parameterTypes\":[]}";
        assertThrows(
                JSONException.class,
                () -> JSON.parseObject(methodJson, Method.class, JSONReader.Feature.SupportClassForName)
        );

        String paramDeniedJson = "{\"declaringClass\":\"" + SampleTarget.class.getName()
                + "\",\"name\":\"touch\",\"parameterTypes\":[\"java.lang.ClassLoader\"]}";
        assertThrows(
                JSONException.class,
                () -> JSON.parseObject(paramDeniedJson, Method.class, JSONReader.Feature.SupportClassForName)
        );

        JSONReader.AutoTypeBeforeHandler allowSample = JSONReader.autoTypeFilter(SampleTarget.class.getName());
        String okFieldJson = "{\"declaringClass\":\"" + SampleTarget.class.getName() + "\",\"name\":\"name\"}";
        Field f = JSON.parseObject(okFieldJson, Field.class, allowSample, JSONReader.Feature.SupportClassForName);
        assertNotNull(f);
        assertEquals("name", f.getName());

        String okMethodJson = "{\"declaringClass\":\"" + SampleTarget.class.getName()
                + "\",\"name\":\"touch\",\"parameterTypes\":[\"java.lang.String\"]}";
        Method m = JSON.parseObject(okMethodJson, Method.class, allowSample, JSONReader.Feature.SupportClassForName);
        assertNotNull(m);
        assertEquals("touch", m.getName());
    }

    @Test
    public void testMapAutoTypeBeforeHandlerSkipsTypeKey_7901() {
        JSONReader.AutoTypeBeforeHandler filter = JSONReader.autoTypeFilter("java.util.HashMap");
        String json = "{\"@type\":\"java.util.HashMap\",\"k\":\"v\"}";

        Map<String, String> strMap = JSON.parseObject(
                json,
                new TypeReference<Map<String, String>>() {
                }.getType(),
                filter
        );
        assertEquals(1, strMap.size());
        assertEquals("v", strMap.get("k"));
        assertFalse(strMap.containsKey("@type"));

        Map<String, Object> objMap = JSON.parseObject(
                json,
                new TypeReference<Map<String, Object>>() {
                }.getType(),
                filter
        );
        assertEquals(1, objMap.size());
        assertEquals("v", objMap.get("k"));
        assertFalse(objMap.containsKey("@type"));
    }

    @Test
    public void testReadBigDecimalDigitLimit_7960() {
        char[] digits = new char[10005];
        Arrays.fill(digits, '9');
        String tooLong = new String(digits);
        assertThrows(JSONException.class, () -> JSON.parseObject(tooLong, BigDecimal.class));
        assertThrows(JSONException.class, () -> JSON.parseObject(tooLong.getBytes(StandardCharsets.UTF_8), BigDecimal.class));
        assertThrows(JSONException.class, () -> JSON.parseObject("\"" + tooLong + "\"", BigDecimal.class));
        assertThrows(
                JSONException.class,
                () -> JSON.parseObject(("\"" + tooLong + "\"").getBytes(StandardCharsets.UTF_8), BigDecimal.class)
        );

        assertEquals(new BigDecimal("12345.6789"), JSON.parseObject("12345.6789", BigDecimal.class));
    }

    @Test
    public void testFieldNameEscapeTruncation_7922() {
        assertThrows(JSONException.class, () -> JSON.parseObject("{\"a\\".getBytes(StandardCharsets.UTF_8)));
        assertThrows(JSONException.class, () -> JSON.parseObject("{\"\\u4e2d\\".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    public void testTruncatedUnquotedFieldName_7941() {
        assertThrows(
                JSONException.class,
                () -> JSON.parseObject("{a", SkipTarget.class, JSONReader.Feature.AllowUnQuotedFieldNames)
        );
        assertThrows(
                JSONException.class,
                () -> JSON.parseObject("{a".getBytes(StandardCharsets.UTF_8), SkipTarget.class, JSONReader.Feature.AllowUnQuotedFieldNames)
        );
        assertThrows(
                JSONException.class,
                () -> JSON.parseObject("{\u4e2d".getBytes(StandardCharsets.UTF_8), SkipTarget.class, JSONReader.Feature.AllowUnQuotedFieldNames)
        );
    }

    @Test
    public void testUtf16SkipStringTruncatedEscape_7945() {
        assertThrows(JSONException.class, () -> JSON.parseObject("{\"skip\":\"\\\\", SkipTarget.class));
        assertThrows(JSONException.class, () -> JSON.parseObject("{\"skip\":\"\\u12", SkipTarget.class));
    }

    @Test
    public void testRestoreWriterContextFeaturesOnThrow_7991() {
        JSONWriter.Context context = JSONFactory.createWriteContext();
        context.configFilter((ValueFilter) (object, name, value) -> value);
        assertThrows(RuntimeException.class, () -> JSON.writeTo(new ByteArrayOutputStream(), new FeatureHolder(), context));
        assertFalse(context.isEnabled(JSONWriter.Feature.NotWriteEmptyArray));
        assertEquals("{\"list\":[]}", JSON.toJSONString(new Page(), context));
    }

    @Test
    public void testPreferNonBridgeSetter_7925() throws Exception {
        Method real = StringSetter.class.getMethod("setValue", String.class);
        Method bridge = StringSetter.class.getMethod("setValue", Object.class);
        assertFalse(real.isBridge());
        assertTrue(bridge.isBridge());

        FieldReader<StringSetter> realReader = ObjectReaderCreator.INSTANCE.createFieldReader(
                StringSetter.class,
                "value",
                String.class,
                String.class,
                real
        );
        FieldReader<StringSetter> bridgeReader = ObjectReaderCreator.INSTANCE.createFieldReader(
                StringSetter.class,
                "value",
                Object.class,
                Object.class,
                bridge
        );
        assertTrue(realReader.compareTo(bridgeReader) < 0);
        assertTrue(bridgeReader.compareTo(realReader) > 0);
    }

    @Test
    public void testTypeUtilsCompareByteAndShort_8002() {
        assertTrue(TypeUtils.compare((byte) 1, (short) 2) < 0);
        assertEquals(0, TypeUtils.compare((byte) 5, (short) 5));
        assertTrue(TypeUtils.compare((short) 10, (byte) 3) > 0);
        assertEquals(0, TypeUtils.compare((byte) 7, 7L));
        assertEquals(0, TypeUtils.compare((short) 7, new BigDecimal("7")));
    }

    @Test
    public void testGetterNameSingleCharAfterAcronym() {
        assertEquals("AB", BeanUtils.getterName("getAB", "CamelCase"));
        assertEquals("q", BeanUtils.getterName("getQ", "CamelCase"));
    }
}

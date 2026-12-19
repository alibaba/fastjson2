package com.alibaba.fastjson2.issues_7000;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONB;
import com.alibaba.fastjson2.JSONWriter;
import com.alibaba.fastjson2.annotation.JSONField;
import com.alibaba.fastjson2.writer.ObjectWriter;
import com.alibaba.fastjson2.writer.ObjectWriterCreator;
import com.alibaba.fastjson2.writer.ObjectWriterCreatorASM;
import com.fasterxml.jackson.annotation.JsonFormat;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static com.alibaba.fastjson2.JSONWriter.Feature.BeanToArray;
import static com.alibaba.fastjson2.JSONWriter.Feature.WriteNonStringValueAsString;
import static com.alibaba.fastjson2.JSONWriter.Feature.WriteNullListAsEmpty;
import static com.alibaba.fastjson2.JSONWriter.Feature.WriteNullNumberAsZero;
import static com.fasterxml.jackson.annotation.JsonFormat.Shape.NUMBER;
import static com.fasterxml.jackson.annotation.JsonFormat.Shape.STRING;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("regression")
@Tag("compat-jackson")
public class Issue7734 {
    @Test
    public void test() {
        Bean bean = new Bean();
        bean.quantity = new BigDecimal("6.56000000001");
        assertEquals("{\"quantity\":\"6.56000000001\"}", JSON.toJSONString(bean));
        assertEquals(bean.quantity, JSON.parseObject(JSON.toJSONString(bean), Bean.class).quantity);
        assertEquals(bean.quantity, JSONB.parseObject(JSONB.toBytes(bean), Bean.class).quantity);
        assertEquals("{}", JSON.toJSONString(new Bean()));
    }

    @Test
    public void testIntegerScale() {
        Bean bean = new Bean();
        bean.quantity = new BigDecimal("200");
        assertEquals("{\"quantity\":\"200\"}", JSON.toJSONString(bean));
    }

    @Test
    public void testBigDecimalArray() {
        BeanArray bean = new BeanArray();
        bean.values = new BigDecimal[]{new BigDecimal("200"), new BigDecimal("300")};
        assertEquals("{\"values\":[\"200\",\"300\"]}", JSON.toJSONString(bean));
    }

    @Test
    public void testDouble() {
        BeanDouble bean = new BeanDouble();
        bean.price = 6.56;
        assertEquals("{\"price\":\"6.56\"}", JSON.toJSONString(bean));
    }

    public static class Bean {
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        public BigDecimal quantity;
    }

    public static class BeanArray {
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        public BigDecimal[] values;
    }

    public static class BeanDouble {
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        public Double price;
    }

    @Test
    public void numericFieldsOverrideDatePattern() {
        String expected = "{\"amount\":200.125,\"count\":5,\"date\":\"2020-01-02\",\"id\":1690000000000,\"price\":1.5}";
        assertEquals(expected, JSON.toJSONString(new DatePattern()));
        assertEquals(expected, new String(JSON.toJSONBytes(new DatePattern()), StandardCharsets.UTF_8));
        assertEquals(1690000000000L, JSONB.parseObject(JSONB.toBytes(new DatePattern())).get("id"));
    }

    @JsonFormat(pattern = "yyyy-MM-dd")
    public static class DatePattern {
        @JsonFormat(shape = NUMBER)
        public BigDecimal amount = new BigDecimal("200.125");

        @JsonFormat(shape = NUMBER, pattern = "yyyy-MM-dd")
        public long id = 1690000000000L;

        @JsonFormat(shape = NUMBER)
        public int getCount() {
            return 5;
        }

        @JsonFormat(shape = STRING)
        public LocalDateTime getDate() {
            return LocalDateTime.of(2020, 1, 2, 3, 4);
        }

        @JsonFormat(shape = NUMBER)
        public double getPrice() {
            return 1.5;
        }
    }

    @Test
    public void inheritedNumberShape() {
        String expected = "{\"count\":7,\"date\":1690000000000,\"id\":200,\"values\":[\"1.5\"]}";
        assertEquals(expected, JSON.toJSONString(new NumberShape()));
        NumberShape parsed = JSON.parseObject("{\"count\":3,\"date\":1660000000000,\"id\":100}", NumberShape.class);
        assertEquals(3, parsed.count);
        assertEquals(100L, parsed.id);
        assertEquals(new Date(1660000000000L), parsed.date);
    }

    @JsonFormat(shape = NUMBER)
    public static class NumberShape {
        public int count = 7;
        public Date date = new Date(1690000000000L);
        public long id = 200;

        @JsonFormat(shape = STRING)
        public Double[] getValues() {
            return new Double[]{1.5};
        }
    }

    @Test
    public void explicitPatternsAndDates() {
        assertEquals("{\"amount\":7.00,\"date\":1690000000000,\"value\":5}", JSON.toJSONString(new Formats()));
    }

    public static class Formats {
        @JsonFormat(pattern = "0.00")
        public BigDecimal amount = BigDecimal.valueOf(7);

        @JsonFormat(shape = NUMBER)
        public Date date = new Date(1690000000000L);

        @JsonFormat(shape = NUMBER)
        public int value = 5;
    }

    @Test
    public void polymorphicDecimals() {
        Polymorphic bean = new Polymorphic();
        bean.number = bean.text = bean.value = BigDecimal.valueOf(200);
        assertEquals("{\"number\":200,\"text\":\"200\",\"value\":\"200\"}", JSON.toJSONString(bean));

        bean.number = bean.text = new BigDecimal[]{new BigDecimal("1.23"), new BigDecimal("4.56")};
        assertEquals("{\"number\":[1.23,4.56],\"text\":[\"1.23\",\"4.56\"],\"value\":\"200\"}", JSON.toJSONString(bean));
    }

    public static class Polymorphic {
        @JsonFormat(shape = NUMBER)
        public Object number;

        @JsonFormat(shape = STRING)
        public Object text;

        @JsonFormat(shape = STRING)
        public Number value;
    }

    @Test
    public void lists() {
        Lists bean = new Lists();
        bean.amounts = Arrays.asList(BigDecimal.valueOf(200), BigDecimal.valueOf(7));
        bean.doubles = Arrays.asList(1.5D, 2.0D);
        bean.floats = Arrays.asList(1.5F, 2.0F);
        bean.numbers = bean.amounts;
        assertEquals("{\"amounts\":[\"200\",\"7\"],\"doubles\":[\"1.5\",\"2.0\"],"
                + "\"floats\":[\"1.5\",\"2.0\"],\"numbers\":[200,7]}", JSON.toJSONString(bean));
        assertEquals(bean.amounts, JSONB.parseObject(JSONB.toBytes(bean), Lists.class).amounts);
    }

    public static class Lists {
        @JsonFormat(shape = STRING)
        public List<BigDecimal> amounts;

        @JsonFormat(shape = STRING)
        public List<Double> doubles;

        @JsonFormat(shape = STRING)
        public List<Float> floats;

        @JsonFormat(shape = NUMBER)
        public List<BigDecimal> numbers;
    }

    @Test
    public void arrays() {
        assertEquals("{\"decimals\":[1.23,4.56],\"doubles\":[1.5,2.0],\"floats\":[1.5,2.0],"
                + "\"quotedDoubles\":[\"1.5\",\"2.0\"],\"quotedFloats\":[\"1.5\",\"2.0\"]}", JSON.toJSONString(new NumericArrays()));
    }

    public static class NumericArrays {
        @JsonFormat(shape = NUMBER)
        public BigDecimal[] decimals = {new BigDecimal("1.23"), new BigDecimal("4.56")};

        @JsonFormat(shape = NUMBER)
        public Double[] doubles = {1.5, 2.0};

        @JsonFormat(shape = NUMBER)
        public Float[] floats = {1.5F, 2.0F};

        @JsonFormat(shape = STRING)
        public Double[] quotedDoubles = {1.5, 2.0};

        @JsonFormat(shape = STRING)
        public Float[] quotedFloats = {1.5F, 2.0F};
    }

    @Test
    public void floatingPointShapes() {
        FloatingPoint bean = new FloatingPoint();
        assertEquals("{\"a\":\"1.5\",\"b\":\"2.5\",\"c\":\"3.5\",\"d\":\"4.5\",\"plain\":5.5}", JSON.toJSONString(bean));
        assertEquals(bean.c, JSONB.parseObject(JSONB.toBytes(bean), FloatingPoint.class).c);
        assertEquals("{\"d\":1.5,\"f\":2.5}", JSON.toJSONString(new BoxedNumbers()));
    }

    public static class FloatingPoint {
        @JsonFormat(shape = STRING)
        public double a = 1.5;

        @JsonFormat(shape = STRING)
        public Double b = 2.5;

        @JsonFormat(shape = STRING)
        public Float c = 3.5F;

        @JsonFormat(shape = STRING)
        public float d = 4.5F;

        public double plain = 5.5;
    }

    public static class BoxedNumbers {
        @JsonFormat(shape = NUMBER)
        public Double d = 1.5;

        @JsonFormat(shape = NUMBER)
        public Float f = 2.5F;
    }

    @ParameterizedTest
    @MethodSource("com.alibaba.fastjson2.TestUtils#writerCreators")
    public void arrayMapping(ObjectWriterCreator creator) {
        ObjectWriter<FloatingPoint> writer = creator.createObjectWriter(FloatingPoint.class);
        FloatingPoint bean = new FloatingPoint();
        try (JSONWriter text = JSONWriter.of(BeanToArray);
                JSONWriter binary = JSONWriter.ofJSONB(BeanToArray)) {
            writer.write(text, bean, null, null, 0);
            writer.write(binary, bean, null, null, 0);
            assertEquals("[\"1.5\",\"2.5\",\"3.5\",\"4.5\",5.5]", text.toString());
            assertArrayEquals(JSONB.toBytes(new Object[]{"1.5", "2.5", "3.5", "4.5", 5.5}), binary.getBytes());
        }
    }

    @ParameterizedTest
    @MethodSource("com.alibaba.fastjson2.TestUtils#writerCreators")
    public void jsonbWriterFeatures(ObjectWriterCreator creator) {
        ObjectWriter<Plain> writer = creator.createObjectWriter(Plain.class);
        Plain bean = new Plain();
        try (JSONWriter quoted = JSONWriter.ofJSONB(BeanToArray, WriteNonStringValueAsString);
                JSONWriter binary = JSONWriter.ofJSONB(BeanToArray)) {
            writer.write(quoted, bean, null, null, 0);
            writer.write(binary, bean, null, null, 0);
            assertArrayEquals(JSONB.toBytes(new Object[]{"1.5", "2.5", null}), quoted.getBytes());
            assertArrayEquals(JSONB.toBytes(new Object[]{1.5, 2.5F, null}), binary.getBytes());
        }
    }

    public static class Plain {
        public Double d = 1.5;
        public float f = 2.5F;
        public Float optional;
    }

    @Test
    public void jsonbQuotingPreservesOtherFields() {
        ObjectWriter<MixedDefaults> writer = ObjectWriterCreatorASM.INSTANCE.createObjectWriter(MixedDefaults.class);
        MixedDefaults bean = new MixedDefaults();
        try (JSONWriter plain = JSONWriter.ofJSONB(BeanToArray, WriteNullListAsEmpty);
                JSONWriter quoted = JSONWriter.ofJSONB(BeanToArray, WriteNullListAsEmpty, WriteNonStringValueAsString)) {
            writer.write(plain, bean, null, null, 0);
            writer.write(quoted, bean, null, null, 0);
            assertEquals(Arrays.asList(1.5, (byte) 6, 0, (short) 7, Collections.emptyList()), JSONB.parseArray(plain.getBytes()));
            assertEquals(Arrays.asList("1.5", (byte) 6, 0, (short) 7, Collections.emptyList()), JSONB.parseArray(quoted.getBytes()));
        }
    }

    public static class MixedDefaults {
        public double amount = 1.5;
        public byte code = 6;

        @JSONField(serializeFeatures = WriteNullNumberAsZero)
        public Integer count;

        public short quantity = 7;
        public List<String> tags;
    }

    @Test
    public void jsonbQuotedListItems() {
        Plain item = new Plain();
        item.d = -Double.MIN_NORMAL;
        item.f = -Float.MAX_VALUE;
        item.optional = 3.5F;
        Rows bean = new Rows();
        bean.rows = Collections.nCopies(512, item);
        ObjectWriter<Rows> writer = ObjectWriterCreatorASM.INSTANCE.createObjectWriter(Rows.class);
        try (JSONWriter quoted = JSONWriter.ofJSONB(BeanToArray, WriteNonStringValueAsString)) {
            writer.write(quoted, bean, null, null, 0);
            List<String> row = Arrays.asList(item.d.toString(), Float.toString(item.f), "3.5");
            List<List<String>> expected = Collections.nCopies(bean.rows.size(), row);
            assertArrayEquals(JSONB.toBytes(Collections.singletonList(expected)), quoted.getBytes());
        }
    }

    public static class Rows {
        public List<Plain> rows;
    }

    @ParameterizedTest
    @MethodSource("com.alibaba.fastjson2.TestUtils#writerCreators")
    public void jsonbGetterFeatures(ObjectWriterCreator creator) {
        ObjectWriter<GetterFeatures> writer = creator.createObjectWriter(GetterFeatures.class);
        GetterFeatures bean = new GetterFeatures();
        try (JSONWriter binary = JSONWriter.ofJSONB(BeanToArray);
                JSONWriter object = JSONWriter.ofJSONB()) {
            writer.write(binary, bean, null, null, 0);
            writer.write(object, bean, null, null, 0);
            assertEquals(Arrays.asList("1.5", "2.5", 0D, 0F), JSONB.parseArray(binary.getBytes()));
            assertEquals("{\"amount\":\"1.5\",\"price\":\"2.5\",\"zeroDouble\":0.0,\"zeroFloat\":0.0}",
                    JSONB.parseObject(object.getBytes()).toJSONString());
        }
    }

    public static class GetterFeatures {
        @JSONField(serializeFeatures = WriteNonStringValueAsString)
        public Double getAmount() {
            return 1.5;
        }

        @JSONField(serializeFeatures = WriteNonStringValueAsString)
        public float getPrice() {
            return 2.5F;
        }

        @JSONField(serializeFeatures = {WriteNonStringValueAsString, WriteNullNumberAsZero})
        public Double getZeroDouble() {
            return null;
        }

        @JSONField(serializeFeatures = {WriteNonStringValueAsString, WriteNullNumberAsZero})
        public Float getZeroFloat() {
            return null;
        }
    }

    @ParameterizedTest
    @MethodSource("com.alibaba.fastjson2.TestUtils#writerCreators")
    public void mixedArrayMapping(ObjectWriterCreator creator) {
        ObjectWriter<Mixed> writer = creator.createObjectWriter(Mixed.class);
        try (JSONWriter binary = JSONWriter.ofJSONB(BeanToArray);
                JSONWriter quoted = JSONWriter.ofJSONB(BeanToArray, WriteNonStringValueAsString);
                JSONWriter text = JSONWriter.ofUTF8(BeanToArray)) {
            Mixed bean = new Mixed();
            writer.write(binary, bean, null, null, 0);
            writer.write(quoted, bean, null, null, 0);
            writer.write(text, bean, null, null, 0);
            assertEquals(Arrays.asList("1.5", "6", "7", "8", "10", "11"), JSONB.parseArray(binary.getBytes()));
            assertArrayEquals(binary.getBytes(), quoted.getBytes());
            assertEquals("[\"1.5\",\"6\",\"7\",\"8\",\"10\",\"11\"]", text.toString());
        }
    }

    public static class Mixed {
        @JsonFormat(shape = STRING)
        public Double amount = 1.5;

        @JsonFormat(shape = STRING)
        public byte code = 6;

        @JsonFormat(shape = STRING)
        public int count = 7;

        @JsonFormat(shape = STRING)
        public long id = 8;

        @JsonFormat(shape = STRING)
        public short quantity = 10;

        @JSONField(serializeFeatures = WriteNonStringValueAsString)
        public int getTotal() {
            return 11;
        }
    }
}

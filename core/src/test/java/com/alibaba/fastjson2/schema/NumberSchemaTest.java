package com.alibaba.fastjson2.schema;

import com.alibaba.fastjson2.JSONObject;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("schema")
public class NumberSchemaTest {
    @Test
    public void test() {
        NumberSchema schema = (NumberSchema) JSONSchema.of(
                JSONObject.of(
                        "minimum", 10,
                        "type", "number"
                )
        );
        assertTrue(schema.equals(schema));
        assertFalse(schema.equals(null));
        assertFalse(schema.equals(new Object()));

        assertFalse(
                schema.validate(Long.valueOf(9))
                        .isSuccess()
        );
        assertTrue(
                schema.validate(Long.valueOf(10))
                        .isSuccess()
        );
        assertTrue(
                schema.validate((Long) null)
                        .isSuccess()
        );

        assertFalse(
                schema.validate(Integer.valueOf(9))
                        .isSuccess()
        );
        assertTrue(
                schema.validate(Integer.valueOf(10))
                        .isSuccess()
        );
        assertTrue(
                schema.validate((Integer) null)
                        .isSuccess()
        );

        assertFalse(
                schema.validate(Float.valueOf(9))
                        .isSuccess()
        );
        assertTrue(
                schema.validate(Float.valueOf(10))
                        .isSuccess()
        );
        assertTrue(
                schema.validate((Float) null)
                        .isSuccess()
        );

        assertFalse(
                schema.validate(Double.valueOf(9))
                        .isSuccess()
        );
        assertTrue(
                schema.validate(Double.valueOf(10))
                        .isSuccess()
        );
        assertTrue(
                schema.validate((Double) null)
                        .isSuccess()
        );
    }

    @Test
    public void decimalBounds() {
        BigDecimal aboveOne = new BigDecimal("1.00000000000000001");
        BigDecimal belowOne = new BigDecimal("0.99999999999999999");

        JSONSchema minimum = JSONSchema.of(JSONObject.of("type", "number", "minimum", aboveOne));
        assertFalse(minimum.isValid(1.0));
        assertTrue(minimum.isValid(Math.nextUp(1.0)));

        JSONSchema exclusiveMinimum = JSONSchema.of(JSONObject.of("type", "number", "exclusiveMinimum", belowOne));
        assertTrue(exclusiveMinimum.isValid(1.0));
        assertFalse(exclusiveMinimum.isValid(Math.nextDown(1.0)));

        JSONSchema maximum = JSONSchema.of(JSONObject.of("type", "number", "maximum", belowOne));
        assertFalse(maximum.isValid(1.0));
        assertTrue(maximum.isValid(Math.nextDown(1.0)));

        JSONSchema exclusiveMaximum = JSONSchema.of(JSONObject.of("type", "number", "exclusiveMaximum", aboveOne));
        assertTrue(exclusiveMaximum.isValid(1.0));
        assertFalse(exclusiveMaximum.isValid(Math.nextUp(1.0)));
    }

    @Test
    public void integerBounds() {
        long bound = 9007199254740993L;
        double value = 9007199254740992.0;
        JSONSchema minimum = JSONSchema.of(JSONObject.of("type", "number", "minimum", bound));
        assertFalse(minimum.isValid(value));
        assertTrue(minimum.isValid(Math.nextUp(value)));

        JSONSchema maximum = JSONSchema.of(JSONObject.of("type", "number", "exclusiveMaximum", bound));
        assertTrue(maximum.isValid(value));
        assertFalse(maximum.isValid(Math.nextUp(value)));
    }

    @Test
    public void exactIntegerBounds() {
        for (long bound : new long[]{Long.MIN_VALUE, -(1L << 60), 1L << 60}) {
            double value = bound;
            JSONSchema minimum = JSONSchema.of(JSONObject.of("type", "number", "minimum", bound));
            JSONSchema maximum = JSONSchema.of(JSONObject.of("type", "number", "maximum", bound));
            assertTrue(minimum.isValid(value));
            assertTrue(maximum.isValid(value));
            assertFalse(minimum.isValid(Math.nextDown(value)));
            assertFalse(maximum.isValid(Math.nextUp(value)));
        }
    }

    @Test
    public void exactWideDecimalBounds() {
        BigDecimal bound = BigDecimal.valueOf(2).pow(70);
        double value = Math.scalb(1.0, 70);
        JSONSchema minimum = JSONSchema.of(JSONObject.of("type", "number", "minimum", bound));
        JSONSchema maximum = JSONSchema.of(JSONObject.of("type", "number", "maximum", bound));
        assertTrue(minimum.isValid(value));
        assertTrue(maximum.isValid(value));

        JSONSchema decimalMaximum = JSONSchema.of(JSONObject.of("type", "number", "maximum", new BigDecimal("0.1")));
        assertTrue(decimalMaximum.isValid(0.1));
    }

    @Test
    public void nonFiniteExclusiveBounds() {
        BigDecimal huge = new BigDecimal("1e400");
        JSONSchema maximum = JSONSchema.of(JSONObject.of("type", "number", "exclusiveMaximum", huge));
        assertFalse(maximum.isValid(Double.POSITIVE_INFINITY));

        JSONSchema minimum = JSONSchema.of(JSONObject.of("type", "number", "exclusiveMinimum", huge.negate()));
        assertFalse(minimum.isValid(Double.NEGATIVE_INFINITY));
    }
}

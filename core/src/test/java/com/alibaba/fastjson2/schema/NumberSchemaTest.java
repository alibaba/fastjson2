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
    public void doubleAtRoundedIntegerBound() {
        long bound = 9007199254740993L;
        double value = 9007199254740992D;
        assertFalse(JSONSchema.of(JSONObject.of("type", "number", "minimum", bound)).isValid(value));
        assertTrue(JSONSchema.of(JSONObject.of("type", "number", "exclusiveMaximum", bound)).isValid(value));
        assertFalse(JSONSchema.of(JSONObject.of("type", "number", "maximum", -bound)).isValid(-value));
        assertTrue(JSONSchema.of(JSONObject.of("type", "number", "exclusiveMinimum", -bound)).isValid(-value));
    }

    @Test
    public void doubleAtLongLimits() {
        assertTrue(JSONSchema.of(JSONObject.of("type", "number", "minimum", Long.MIN_VALUE)).isValid((double) Long.MIN_VALUE));
        assertFalse(JSONSchema.of(JSONObject.of("type", "number", "maximum", Long.MAX_VALUE)).isValid((double) Long.MAX_VALUE));
    }

    @Test
    public void doubleAtRoundedDecimalBound() {
        BigDecimal bound = new BigDecimal("0.100000000000000001");
        assertFalse(JSONSchema.of(JSONObject.of("type", "number", "minimum", bound)).isValid(0.1D));
        assertTrue(JSONSchema.of(JSONObject.of("type", "number", "exclusiveMaximum", bound)).isValid(0.1D));
        assertTrue(JSONSchema.of(JSONObject.of("type", "number", "minimum", new BigDecimal("0.1"))).isValid(0.1D));
        assertFalse(JSONSchema.of(JSONObject.of("type", "number", "exclusiveMinimum", 0)).isValid(-0.0D));
    }
}

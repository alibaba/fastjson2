package com.alibaba.fastjson2.issues_2800;

import com.alibaba.fastjson2.JSONB;
import com.alibaba.fastjson2.JSONException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("regression")
@Tag("date")
public class Issue2832 {
    @ParameterizedTest
    @ValueSource(classes = {LocalDate.class, LocalDateTime.class})
    public void invalidDateString(Class<?> type) {
        String input = "2020-01-01  ";
        byte[] bytes = JSONB.toBytes(input);
        JSONException error = assertThrows(JSONException.class, () -> JSONB.parseObject(bytes, type));
        assertTrue(error.getMessage().contains(type.getSimpleName()), error.getMessage());
        assertTrue(error.getMessage().contains(input), error.getMessage());
    }
}

package com.alibaba.fastjson2.support.csv;

import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class CSVReaderTrailingEmptyFieldTest {
    @Test
    public void readLine() {
        assertLine("a,\n", "a", "");
        assertLine("a,,", "a", "", "");
        assertLine(",\n", "", "");
        assertLine("\"a\",\n", "a", "");
        assertLine("a,\"b,c\",\n", "a", "b,c", "");
        assertLine("a,\"\"\n", "a", "");
        assertLine("\"\"\n", "");
        assertLine("a,,b\n", "a", "", "b");
        assertLine("a\n", "a");
        assertLine("\"a\"\n", "a");
        assertLine("a,\"b\"\n", "a", "b");
        assertArrayEquals(new String[0], CSVReader.of(new byte[]{'\n'}).readLine());
    }

    @Test
    public void headerDistinguishesEmptyAndMissingFields() {
        for (CSVReader<?> reader : readers("first,second\na,\nb\n")) {
            assertEquals(Arrays.asList("first", "second"), reader.readHeader());
            assertArrayEquals(new String[]{"a", ""}, reader.readLine());
            assertArrayEquals(new String[]{"b", null}, reader.readLine());
        }
    }

    @Test
    public void typedEmptyField() {
        String input = "1,\n";
        for (CSVReader<?> reader : new CSVReader<?>[]{
                CSVReader.of(input.getBytes(StandardCharsets.UTF_8), Integer.class, Integer.class),
                CSVReader.of(input.toCharArray(), Integer.class, Integer.class),
                CSVReader.of(new StringReader(input), Integer.class, Integer.class)
        }) {
            assertArrayEquals(new Object[]{1, null}, reader.readLineValues());
        }
    }

    @Test
    public void readAll() {
        assertCallbacks("a,\n", "0:a", "1:");
        assertCallbacks("a,,", "0:a", "1:", "2:");
        assertCallbacks(",\n", "0:", "1:");
        assertCallbacks("\"a\",\n", "0:a", "1:");
        assertCallbacks("a,\"b,c\",\n", "0:a", "1:b,c", "2:");
        assertCallbacks("a,\"\"\n", "0:a", "1:");
        assertCallbacks("\"\"\n", "0:");
        assertCallbacks("a\n", "0:a");
        assertCallbacks("\"a\"\n", "0:a");
        assertCallbacks("a,\"b\"\n", "0:a", "1:b");
        assertCallbacks("\n");
    }

    private static CSVReader<?>[] readers(String input) {
        return new CSVReader<?>[]{
                CSVReader.of(input.getBytes(StandardCharsets.UTF_8)),
                CSVReader.of(input.toCharArray()),
                CSVReader.of(new StringReader(input))
        };
    }

    private static void assertLine(String input, String... expected) {
        for (CSVReader<?> reader : readers(input)) {
            assertArrayEquals(expected, reader.readLine());
        }
    }

    private static void assertCallbacks(String input, String... expected) {
        List<String> byteValues = new ArrayList<>();
        CSVReader.of(input.getBytes(StandardCharsets.UTF_8),
                (row, column, bytes, off, len, charset) -> byteValues.add(column + ":" + new String(bytes, off, len, charset)))
                .readAll();
        assertEquals(Arrays.asList(expected), byteValues);

        List<String> charValues = new ArrayList<>();
        char[] chars = input.toCharArray();
        CSVReader.of(chars, 0, chars.length,
                (row, column, bytes, off, len) -> charValues.add(column + ":" + new String(bytes, off, len)))
                .readAll();
        assertEquals(Arrays.asList(expected), charValues);
    }
}

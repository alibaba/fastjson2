package com.alibaba.fastjson2.support.csv;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public class CSVReaderUTF8RowCountTest {
    @Test
    public void readRows() throws Exception {
        try (CSVReader<?> reader = CSVReader.of(bytes("a,b\nc,d\n"))) {
            assertTwoRows(reader);
        }
        try (CSVReader<?> reader = CSVReader.of(bytes("a,b\r\nc,d"))) {
            assertTwoRows(reader);
        }
        // The InputStream factory selects the UTF-16 reader on JDK 8.
        try (CSVReader<?> reader = new CSVReaderUTF8<>(
                new ByteArrayInputStream(bytes("a,b\r\nc,d")), StandardCharsets.UTF_8, new Type[0])) {
            assertTwoRows(reader);
        }
    }

    @Test
    public void header() throws Exception {
        try (CSVReader<?> reader = CSVReader.of(bytes("first,second\na,b\nc,d\n"))) {
            assertEquals(Arrays.asList("first", "second"), reader.readHeader());
            assertEquals(0, reader.rowCount());
            assertTwoRows(reader);
        }
    }

    @Test
    public void mixedQuotedAndUnquotedRows() throws Exception {
        String input = "a,b\n\"c\",d\ne,f\n";
        try (CSVReader<?> reader = CSVReader.of(bytes(input))) {
            assertArrayEquals(new String[]{"a", "b"}, reader.readLine());
            assertArrayEquals(new String[]{"c", "d"}, reader.readLine());
            assertArrayEquals(new String[]{"e", "f"}, reader.readLine());
            assertEquals(3, reader.rowCount());
            assertNull(reader.readLine());
        }
        List<Integer> rows = new ArrayList<>();
        try (CSVReader<?> reader = CSVReader.of(bytes(input), (row, column, value, off, len, charset) -> rows.add(row))) {
            reader.readAll();
            assertEquals(3, reader.rowCount());
        }
        assertEquals(Arrays.asList(1, 1, 2, 2, 3, 3), rows);
    }

    @Test
    public void emptyLines() throws Exception {
        String input = "a\r\n\r\nb\r\n";
        try (CSVReader<?> reader = CSVReader.of(bytes(input))) {
            assertArrayEquals(new String[]{"a"}, reader.readLine());
            assertEquals(1, reader.rowCount());
            assertArrayEquals(new String[0], reader.readLine());
            assertEquals(2, reader.rowCount());
            assertArrayEquals(new String[]{"b"}, reader.readLine());
            assertEquals(3, reader.rowCount());
        }
        try (CSVReader<?> reader = CSVReader.of(bytes(input))) {
            reader.config(CSVReader.Feature.IgnoreEmptyLine);
            assertArrayEquals(new String[]{"a"}, reader.readLine());
            assertEquals(1, reader.rowCount());
            assertArrayEquals(new String[0], reader.readLine());
            assertEquals(1, reader.rowCount());
            assertArrayEquals(new String[]{"b"}, reader.readLine());
            assertEquals(2, reader.rowCount());
        }
    }

    private static void assertTwoRows(CSVReader<?> reader) {
        assertArrayEquals(new String[]{"a", "b"}, reader.readLine());
        assertEquals(1, reader.rowCount());
        assertArrayEquals(new String[]{"c", "d"}, reader.readLine());
        assertEquals(2, reader.rowCount());
        assertNull(reader.readLine());
        assertEquals(2, reader.rowCount());
    }

    private static byte[] bytes(String input) {
        return input.getBytes(StandardCharsets.UTF_8);
    }
}

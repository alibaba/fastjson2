package com.alibaba.fastjson2;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static com.alibaba.fastjson2.JSONWriter.Feature.UseSingleQuotes;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("writer")
class JSONWriterReferencePrefixTest {
    @Test
    void writeReferenceInArray() {
        try (JSONWriter utf8 = JSONWriter.ofUTF8();
                JSONWriter utf16 = JSONWriter.ofUTF16()) {
            for (JSONWriter writer : new JSONWriter[]{utf8, utf16}) {
                writer.startArray();
                writer.writeReference("$.item");
                writer.endArray();
                assertEquals("[{\"$ref\":\"$.item\"}]", writer.toString());
            }
        }
    }

    @Test
    void writeEightByteName() {
        checkName(JSONWriter.ofUTF8(), "{\"aaaaaaaa\":1}");
        checkName(JSONWriter.ofUTF16(), "{\"aaaaaaaa\":1}");
        checkName(JSONWriter.ofUTF8(UseSingleQuotes), "{'aaaaaaaa':1}");
        checkName(JSONWriter.ofUTF16(UseSingleQuotes), "{'aaaaaaaa':1}");
    }

    private static void checkName(JSONWriter writer, String expected) {
        try (JSONWriter out = writer) {
            out.startObject();
            out.writeName8Raw(0x6161_6161_6161_6161L);
            out.writeInt32(1);
            out.endObject();
            assertEquals(expected, out.toString());
        }
    }
}

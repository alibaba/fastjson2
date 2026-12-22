package com.alibaba.fastjson2.writer;

import com.alibaba.fastjson2.JSONFactory;
import com.alibaba.fastjson2.JSONWriter;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("regression")
public class FieldWriterObjectWriteValueTest {
    public static class PropsValue {
        public String commonField;
    }

    public static class TextPropsValue extends PropsValue {
        public String attrText;
    }

    public static class ButtonPropsValue extends PropsValue {
        public String attrButton;
    }

    public static class BackfillHolder {
        public PropsValue value;
    }

    public static class SortedHolder {
        public PropsValue value;
    }

    public static class ConcurrentHolder {
        public PropsValue value;
    }

    public enum Color {
        RED,
        BLUE
    }

    private static FieldWriterObject valueFieldWriter(Class<?> holderClass) {
        ObjectWriterAdapter<?> writer = (ObjectWriterAdapter<?>) JSONFactory
                .getDefaultObjectWriterProvider().getObjectWriter(holderClass);
        return (FieldWriterObject) writer.getFieldWriters().get(0);
    }

    private static String writeValue(FieldWriterObject fieldWriter, Object holder) {
        try (JSONWriter writer = JSONWriter.of(JSONFactory.createWriteContext())) {
            fieldWriter.writeValue(writer, holder);
            return writer.toString();
        }
    }

    private static TextPropsValue text() {
        TextPropsValue value = new TextPropsValue();
        value.commonField = "common";
        value.attrText = "hello";
        return value;
    }

    private static ButtonPropsValue button() {
        ButtonPropsValue value = new ButtonPropsValue();
        value.commonField = "common";
        value.attrButton = "click";
        return value;
    }

    @Test
    public void testWriteValueBackfillsEmptyWriterSlot() {
        FieldWriterObject fieldWriter = valueFieldWriter(BackfillHolder.class);
        // the value class is published without a writer (creation-time preset or a CAS window):
        // writeValue must resolve and backfill the slot instead of throwing
        // "get value writer error"
        fieldWriter.initValueClass = TextPropsValue.class;
        fieldWriter.initObjectWriter = null;

        BackfillHolder holder = new BackfillHolder();
        holder.value = text();
        String json = writeValue(fieldWriter, holder);
        assertTrue(json.contains("attrText"), json);
        assertNotNull(fieldWriter.initObjectWriter);
    }

    @Test
    public void testWriteValueSortedVariantDoesNotBackfill() {
        FieldWriterObject fieldWriter = valueFieldWriter(SortedHolder.class);
        fieldWriter.initValueClass = TextPropsValue.class;
        fieldWriter.initObjectWriter = null;

        SortedHolder holder = new SortedHolder();
        holder.value = text();
        try (JSONWriter writer = JSONWriter.of(JSONFactory.createWriteContext(JSONWriter.Feature.SortFieldNamesAlphabetically))) {
            fieldWriter.writeValue(writer, holder);
            assertTrue(writer.toString().contains("hello"));
        }
        // a sorted variant writer must never be memoized on the field
        assertNull(fieldWriter.initObjectWriter);
    }

    @Test
    public void testWriteEnumJSONBBackfillsEmptyWriterSlot() {
        FieldWriterObject fieldWriter = new FieldWriterObject(
                "value", 0, 0, null, null, null, Color.class, Color.class, null, null, null);
        fieldWriter.initValueClass = Color.class;
        fieldWriter.initObjectWriter = null;

        try (JSONWriter writer = JSONWriter.ofJSONB(JSONFactory.createWriteContext())) {
            fieldWriter.writeEnumJSONB(writer, Color.RED);
        }
        assertNotNull(fieldWriter.initObjectWriter);
    }

    @Test
    public void testWriteEnumJSONBSortedVariantDoesNotBackfill() {
        FieldWriterObject fieldWriter = new FieldWriterObject(
                "value", 0, 0, null, null, null, Color.class, Color.class, null, null, null);
        fieldWriter.initValueClass = Color.class;
        fieldWriter.initObjectWriter = null;

        try (JSONWriter writer = JSONWriter.ofJSONB(
                JSONFactory.createWriteContext(JSONWriter.Feature.SortFieldNamesAlphabetically))) {
            fieldWriter.writeEnumJSONB(writer, Color.RED);
        }
        // a sorted variant writer must never be memoized on the field
        assertNull(fieldWriter.initObjectWriter);
    }

    @Test
    public void testConcurrentPrimingKeepsClassAndWriterPaired() throws Exception {
        FieldWriterObject fieldWriter = valueFieldWriter(ConcurrentHolder.class);
        ConcurrentHolder textHolder = new ConcurrentHolder();
        textHolder.value = text();
        ConcurrentHolder buttonHolder = new ConcurrentHolder();
        buttonHolder.value = button();

        for (int round = 0; round < 500; round++) {
            fieldWriter.initValueClass = null;
            fieldWriter.initObjectWriter = null;

            CyclicBarrier barrier = new CyclicBarrier(2);
            AtomicReference<Throwable> error = new AtomicReference<>();
            Thread textThread = primeThread(fieldWriter, textHolder, barrier, error);
            Thread buttonThread = primeThread(fieldWriter, buttonHolder, barrier, error);
            textThread.start();
            buttonThread.start();
            textThread.join();
            buttonThread.join();
            assertNull(error.get());

            // the thread winning the value-class CAS publishes its writer right after
            assertNotNull(fieldWriter.initObjectWriter);
            // a mismatched pair (the value class of one subclass with the writer of the other)
            // would invoke a getter that does not exist on the value and throw here
            assertTrue(writeValue(fieldWriter, textHolder).contains("attrText"));
            assertTrue(writeValue(fieldWriter, buttonHolder).contains("attrButton"));
        }
    }

    private static Thread primeThread(FieldWriterObject fieldWriter, Object holder,
            CyclicBarrier barrier, AtomicReference<Throwable> error) {
        return new Thread(() -> {
            try {
                barrier.await();
                writeValue(fieldWriter, holder);
            } catch (Throwable t) {
                error.compareAndSet(null, t);
            }
        });
    }
}

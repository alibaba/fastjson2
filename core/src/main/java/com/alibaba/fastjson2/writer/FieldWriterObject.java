package com.alibaba.fastjson2.writer;

import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONWriter;
import com.alibaba.fastjson2.codec.FieldInfo;
import com.alibaba.fastjson2.util.BeanUtils;

import java.io.Serializable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.concurrent.atomic.AtomicReferenceFieldUpdater;
import java.util.function.Function;

import static com.alibaba.fastjson2.JSONWriter.Feature.*;
import static com.alibaba.fastjson2.util.BeanUtils.SUPER;

public class FieldWriterObject<T>
        extends FieldWriter<T> {
    volatile Class initValueClass;
    final boolean unwrapped;
    final boolean array;
    final boolean number;
    protected boolean writeUsing;

    static final AtomicReferenceFieldUpdater<FieldWriterObject, Class> initValueClassUpdater = AtomicReferenceFieldUpdater.newUpdater(
            FieldWriterObject.class,
            Class.class,
            "initValueClass"
    );

    public FieldWriterObject(
            String name,
            int ordinal,
            long features,
            String format,
            Locale locale,
            String label,
            Type fieldType,
            Class fieldClass,
            Field field,
            Method method,
            Function function
    ) {
        super(name, ordinal, features, format, locale, label, fieldType, fieldClass, field, method, function);
        this.unwrapped = (features & FieldInfo.UNWRAPPED_MASK) != 0;

        if (fieldClass == Currency.class) {
            this.initValueClass = fieldClass;
            this.initObjectWriter = ObjectWriterImplCurrency.INSTANCE_FOR_FIELD;
        }

        array = fieldClass.isArray()
                || Collection.class.isAssignableFrom(fieldClass)
                || fieldClass == AtomicLongArray.class
                || fieldClass == AtomicIntegerArray.class;
        number = Number.class.isAssignableFrom(fieldClass);
    }

    @Override
    public ObjectWriter getInitWriter() {
        return initObjectWriter;
    }

    @Override
    public boolean unwrapped() {
        return unwrapped;
    }

    @Override
    public ObjectWriter getObjectWriter(JSONWriter jsonWriter, Class valueClass) {
        long sortedFeatures = sortedVariantFeatures(jsonWriter);
        if (sortedFeatures != 0) {
            return jsonWriter.getContext().getProvider()
                    .getObjectWriter(valueClass, valueClass, sortedFeatures);
        }

        final Class initValueClass = this.initValueClass;
        if (initValueClass == null || initObjectWriter == ObjectWriterBaseModule.VoidObjectWriter.INSTANCE) {
            return getObjectWriterVoid(jsonWriter, valueClass);
        } else {
            boolean typeMatch = isTypeMatch(valueClass);

            if (typeMatch) {
                ObjectWriter objectWriter;
                if (initObjectWriter == null) {
                    objectWriter = getObjectWriterTypeMatch(jsonWriter, valueClass);
                } else {
                    objectWriter = initObjectWriter;
                }
                return objectWriter;
            } else {
                return getObjectWriterTypeNotMatch(jsonWriter, valueClass);
            }
        }
    }

    /**
     * Returns the merged feature word when this field must be resolved through the sorted writer
     * variant, or 0 when the regular resolution applies. Both {@code getObjectWriter} overrides
     * share this decision so the merged word and the conditions cannot drift apart.
     * <p>
     * {@link ObjectWriterProvider#isFieldNamesSorted(long)} stays the authoritative rule (it also
     * rejects {@code BeanToArray}); the mask test before it only short-circuits the common
     * unsorted path. Sorted writers are never stored on the field writer: not in
     * {@link #initValueClass}/{@link #initObjectWriter}, where a writer resolved under one variant
     * would be reused under the other, and not in a memo of their own, which would keep a value
     * class (and its loader) reachable from the holder's writer after
     * {@link ObjectWriterProvider#cleanup(ClassLoader)}. Explicitly configured writers
     * ({@code @JSONField(writeUsing)}) are always honored instead, {@code $super$} pseudo-fields
     * resolve via {@link #getObjectWriterVoid}'s dedicated branch, Map-valued fields keep the
     * type-carrying resolution (the untyped provider writer would drop the declared key/value
     * types and gain a spurious {@code @type} under WriteClassName), and resolution merges field
     * features so positional output never sorts.
     *
     * @param jsonWriter the writer being used
     * @return the merged feature word, or 0 when the regular resolution applies
     */
    final long sortedVariantFeatures(JSONWriter jsonWriter) {
        return sortedVariantFeatures(jsonWriter, true);
    }

    /**
     * Variant of {@link #sortedVariantFeatures(JSONWriter)} that controls the Map-shaped fields
     * rule. {@code FieldWriterObjectFinal} passes {@code false}: its pre-existing routing never
     * excluded Map-assignable field classes, and a final Map subclass reaches it only through the
     * lambda/JIT overload, where the sorted branch must stay reachable so a sorted context resolves
     * the sorted writer instead of caching a natural one.
     *
     * @param jsonWriter the writer being used
     * @param excludeMap whether Map-assignable field classes keep their type-carrying resolution
     * @return the merged feature word, or 0 when the regular resolution applies
     */
    final long sortedVariantFeatures(JSONWriter jsonWriter, boolean excludeMap) {
        long mergedFeatures = jsonWriter.getFeatures(this.features);
        if ((mergedFeatures & JSONWriter.Feature.SortFieldNamesAlphabetically.mask) != 0
                && ObjectWriterProvider.isFieldNamesSorted(mergedFeatures)
                && !writeUsing
                && format == null
                && !BeanUtils.SUPER.equals(fieldName)
                && (!excludeMap || !Map.class.isAssignableFrom(fieldClass))) {
            return mergedFeatures;
        }
        return 0;
    }

    /**
     * Whether a value of {@code valueClass} is compatible with the writer cached for
     * {@link #initValueClass}. Mirrors the typeMatch check performed on the write path so that
     * {@link ObjectWriterAdapter#toJSONObject(Object)} keeps {@code toJSON} consistent with
     * {@code toJSONString}. Notably this requires an exact class match (plus the writeUsing / Map /
     * List / primitive-boxing exceptions), so a subclass value does NOT match and must be
     * re-resolved by its actual class to avoid silently dropping the subclass fields.
     * Returns {@code false} when {@link #initValueClass} is {@code null} (no value has been
     * observed for this field yet, so nothing is cached to match against).
     */
    public boolean isTypeMatch(Class valueClass) {
        final Class initValueClass = this.initValueClass;
        if (initValueClass == null) {
            return false;
        }
        boolean typeMatch = initValueClass == valueClass
                || (writeUsing && initValueClass.isAssignableFrom(valueClass))
                || (initValueClass == Map.class && initValueClass.isAssignableFrom(valueClass))
                || (initValueClass == List.class && initValueClass.isAssignableFrom(valueClass));
        if (!typeMatch && initValueClass.isPrimitive()) {
            typeMatch = typeMatch(initValueClass, valueClass);
        }
        return typeMatch;
    }

    protected final ObjectWriter getObjectWriterVoid(JSONWriter jsonWriter, Class valueClass) {
        ObjectWriter formattedWriter = null;
        if (BeanUtils.isExtendedMap(valueClass) && SUPER.equals(fieldName)) {
            JSONWriter.Context context = jsonWriter.context;
            boolean fieldBased = ((features | context.getFeatures()) & JSONWriter.Feature.FieldBased.mask) != 0;
            formattedWriter = context.provider.getObjectWriter(fieldType, fieldClass, fieldBased);
            if (initObjectWriter == null) {
                boolean success = initValueClassUpdater.compareAndSet(this, null, valueClass);
                if (success) {
                    initObjectWriterUpdater.compareAndSet(this, null, formattedWriter);
                }
            }
            return formattedWriter;
        }

        if (format == null) {
            formattedWriter = jsonWriter.context.provider.getObjectWriterFromCache(valueClass, valueClass, features | jsonWriter.getFeatures());
        }
        if (formattedWriter instanceof ObjectWriterImplMap && Map.class.isAssignableFrom(fieldClass)) {
            // a Map-valued field keeps its declared key/value types: the shared natural cell for the
            // runtime Map class is untyped and would silently drop them; a custom registered writer
            // (not an impl Map) is honored instead via the declared-type resolution below
            formattedWriter = null;
        }

        final DecimalFormat decimalFormat = this.decimalFormat;
        if (valueClass == Float[].class) {
            if (decimalFormat != null) {
                formattedWriter = new ObjectWriterArrayFinal(Float.class, decimalFormat);
            } else {
                formattedWriter = ObjectWriterArrayFinal.FLOAT_ARRAY;
            }
        } else if (valueClass == Double[].class) {
            if (decimalFormat != null) {
                formattedWriter = new ObjectWriterArrayFinal(Double.class, decimalFormat);
            } else {
                formattedWriter = ObjectWriterArrayFinal.DOUBLE_ARRAY;
            }
        } else if (valueClass == float[].class) {
            if (decimalFormat != null) {
                formattedWriter = new ObjectWriterImplFloatValueArray(decimalFormat);
            } else {
                formattedWriter = ObjectWriterImplFloatValueArray.INSTANCE;
            }
        } else if (valueClass == double[].class) {
            if (decimalFormat != null) {
                formattedWriter = new ObjectWriterImplDoubleValueArray(decimalFormat);
            } else {
                formattedWriter = ObjectWriterImplDoubleValueArray.INSTANCE;
            }
        }

        if (formattedWriter == null) {
            formattedWriter = FieldWriter.getObjectWriter(fieldType, fieldClass, format, locale, valueClass);
        }

        if (formattedWriter == null) {
            formattedWriter = resolveObjectWriter(jsonWriter, valueClass);
            if (!ObjectWriterProvider.isFieldNamesSorted(features | jsonWriter.getFeatures())) {
                boolean success = initValueClassUpdater.compareAndSet(this, null, valueClass);
                if (success) {
                    initObjectWriterUpdater.compareAndSet(this, null, formattedWriter);
                }
            }
        } else {
            if (initObjectWriter == null
                    && !ObjectWriterProvider.isFieldNamesSorted(features | jsonWriter.getFeatures())) {
                boolean success = initValueClassUpdater.compareAndSet(this, null, valueClass);
                if (success) {
                    initObjectWriterUpdater.compareAndSet(this, null, formattedWriter);
                }
            }
        }
        return formattedWriter;
    }

    static boolean typeMatch(Class initValueClass, Class valueClass) {
        return (initValueClass == int.class && valueClass == Integer.class)
                || (initValueClass == long.class && valueClass == Long.class)
                || (initValueClass == boolean.class && valueClass == Boolean.class)
                || (initValueClass == short.class && valueClass == Short.class)
                || (initValueClass == byte.class && valueClass == Byte.class)
                || (initValueClass == float.class && valueClass == Float.class)
                || (initValueClass == double.class && valueClass == Double.class)
                || (initValueClass == char.class && valueClass == Character.class);
    }

    private ObjectWriter getObjectWriterTypeNotMatch(JSONWriter jsonWriter, Class valueClass) {
        if (Map.class.isAssignableFrom(valueClass)) {
            if (fieldClass.isAssignableFrom(valueClass)) {
                return ObjectWriterImplMap.of(fieldType, valueClass);
            } else {
                return ObjectWriterImplMap.of(valueClass);
            }
        } else {
            ObjectWriter objectWriter = null;
            if (format != null) {
                objectWriter = FieldWriter.getObjectWriter(fieldType, fieldClass, format, null, valueClass);
            }
            if (objectWriter == null) {
                objectWriter = resolveObjectWriter(jsonWriter, valueClass);
            }
            return objectWriter;
        }
    }

    private ObjectWriter getObjectWriterTypeMatch(JSONWriter jsonWriter, Class valueClass) {
        ObjectWriter objectWriter;
        if (Map.class.isAssignableFrom(valueClass)) {
            if (fieldClass.isAssignableFrom(valueClass)) {
                objectWriter = ObjectWriterImplMap.of(fieldType, valueClass);
            } else {
                objectWriter = ObjectWriterImplMap.of(valueClass);
            }
        } else {
            objectWriter = resolveObjectWriter(jsonWriter, valueClass);
        }
        if (!ObjectWriterProvider.isFieldNamesSorted(features | jsonWriter.getFeatures())) {
            initObjectWriterUpdater.compareAndSet(this, null, objectWriter);
        }
        return objectWriter;
    }

    /**
     * Resolves the value writer outside the sorted gate. A field-level BeanToArray is passed to the
     * provider so a positional field never takes the sorted variant, also when no natural writer is
     * cached yet; without it this is {@link JSONWriter#getObjectWriter(Class)}.
     */
    final ObjectWriter resolveObjectWriter(JSONWriter jsonWriter, Class valueClass) {
        if ((features & JSONWriter.Feature.BeanToArray.mask) == 0) {
            return jsonWriter.getObjectWriter(valueClass);
        }
        return jsonWriter.context.provider.getObjectWriter(
                valueClass, valueClass, jsonWriter.getFeatures() | JSONWriter.Feature.BeanToArray.mask);
    }

    /**
     * Resolves the writer for a non-null field value, priming the memoized pair on first use.
     * The value class is stored with CAS before the writer so the two can never end up
     * permanently mismatched when threads prime different value classes; both stores are
     * skipped on the sorted variant. A matching value class with an empty writer slot (CAS
     * window, or a creation-time preset without a writer) is resolved and backfilled instead
     * of throwing.
     */
    private ObjectWriter resolveValueWriter(JSONWriter jsonWriter, Class<?> valueClass) {
        ObjectWriter valueWriter;
        final Class initValueClass = this.initValueClass;
        if (initValueClass == null) {
            valueWriter = jsonWriter.getObjectWriter(valueClass);
            if (!ObjectWriterProvider.isFieldNamesSorted(this.features | jsonWriter.getFeatures())) {
                // the field write and the CAS are skipped as a pair on the sorted variant
                if (initValueClassUpdater.compareAndSet(this, null, valueClass)) {
                    initObjectWriterUpdater.compareAndSet(this, null, valueWriter);
                }
            }
        } else if (initValueClass == valueClass) {
            valueWriter = initObjectWriter;
            if (valueWriter == null) {
                valueWriter = jsonWriter.getObjectWriter(valueClass);
                if (!ObjectWriterProvider.isFieldNamesSorted(this.features | jsonWriter.getFeatures())) {
                    initObjectWriterUpdater.compareAndSet(this, null, valueWriter);
                }
            }
        } else {
            valueWriter = jsonWriter.getObjectWriter(valueClass);
        }
        if (valueWriter == null) {
            throw new JSONException("get value writer error, valueType : " + valueClass);
        }
        return valueWriter;
    }

    @Override
    public void writeEnumJSONB(JSONWriter jsonWriter, Enum e) {
        if (e == null) {
            return;
        }

        writeFieldName(jsonWriter);

        Class<?> valueClass = e.getClass();
        ObjectWriter valueWriter = resolveValueWriter(jsonWriter, valueClass);

        valueWriter.writeJSONB(jsonWriter, e, fieldName, fieldType, this.features);
    }

    @Override
    public boolean write(JSONWriter jsonWriter, T object) {
        JSONWriter.Context context = jsonWriter.context;
        long oldFeatures = context.getFeatures();
        context.setFeatures(this.features | oldFeatures);
        try {
            return writeInternal(jsonWriter, object);
        } finally {
            context.setFeatures(oldFeatures);
        }
    }

    private boolean writeInternal(JSONWriter jsonWriter, T object) {
        long features = jsonWriter.getFeatures();

        if (!fieldClassSerializable && (features & JSONWriter.Feature.IgnoreNoneSerializable.mask) != 0) {
            return false;
        }

        if (backReference && jsonWriter.containsReference(object)) {
            return false;
        }

        Object value;
        try {
            value = getFieldValue(object);
        } catch (RuntimeException error) {
            if (jsonWriter.isIgnoreErrorGetter()) {
                return false;
            }
            throw error;
        }

        // (features & JSONWriter.Feature.WriteNullNumberAsZero.mask) != 0
        if (value == null) {
            long nullFeatures = JSONWriter.Feature.WriteNulls.mask;
            if (array) {
                nullFeatures |= WriteNullListAsEmpty.mask;
                nullFeatures |= NullAsDefaultValue.mask;
            } else if (number) {
                nullFeatures |= WriteNullNumberAsZero.mask;
                nullFeatures |= NullAsDefaultValue.mask;
            } else if (fieldClass == Boolean.class) {
                nullFeatures |= WriteNullBooleanAsFalse.mask;
                nullFeatures |= NullAsDefaultValue.mask;
            } else if (fieldClass == String.class) {
                nullFeatures |= WriteNullStringAsEmpty.mask;
                nullFeatures |= NullAsDefaultValue.mask;
            } else {
                nullFeatures |= NullAsDefaultValue.mask;
            }

            if ((features & nullFeatures) == 0) {
                return false;
            }

            writeFieldName(jsonWriter);
            if (array) {
                jsonWriter.writeArrayNull();
            } else if (number) {
                if (fieldClass == Float.class
                        || fieldClass == Double.class
                        || fieldClass == BigDecimal.class) {
                    jsonWriter.writeDecimalNull();
                } else if (fieldClass == Long.class) {
                    jsonWriter.writeInt64Null(features);
                } else {
                    jsonWriter.writeNumberNull();
                }
            } else if (fieldClass == Appendable.class
                    || fieldClass == StringBuffer.class
                    || fieldClass == StringBuilder.class) {
                jsonWriter.writeStringNull();
            } else if ((fieldClass == Boolean.class || fieldClass == AtomicBoolean.class)) {
                jsonWriter.writeBooleanNull();
            } else {
                jsonWriter.writeObjectNull(fieldClass);
            }
            return true;
        }

        if (value == object) {
            if (fieldClass == Throwable.class
                    && field != null
                    && field.getDeclaringClass() == Throwable.class
            ) {
                return false;
            }
        }

        if ((features & JSONWriter.Feature.IgnoreNoneSerializable.mask) != 0 && !(value instanceof Serializable)) {
            return false;
        }

        if ((features & JSONWriter.Feature.IgnoreEmpty.mask) != 0) {
            if ((value instanceof Collection) && ((Collection<?>) value).isEmpty()) {
                return false;
            }

            if ((value instanceof Map) && ((Map<?, ?>) value).isEmpty()) {
                return false;
            }
        }

        boolean refDetect = jsonWriter.isRefDetect(value);
        if (refDetect) {
            if (value == object) {
                writeFieldName(jsonWriter);
                jsonWriter.writeReference("..");
                return true;
            }

            String refPath = jsonWriter.setPath(this, value);
            if (refPath != null) {
                writeFieldName(jsonWriter);
                jsonWriter.writeReference(refPath);
                jsonWriter.popPath(value);
                return true;
            }
        } else if (fieldName.startsWith("this$")) {
            return false;
        }

        Class<?> valueClass = value.getClass();
        if (valueClass == byte[].class) {
            writeBinary(jsonWriter, (byte[]) value);
            return true;
        }

        ObjectWriter valueWriter = getObjectWriter(jsonWriter, valueClass);
        if (valueWriter == null) {
            throw new JSONException("get objectWriter error : " + valueClass);
        }

        if (unwrapped
                && writeWithUnwrapped(jsonWriter, value, features, refDetect, valueWriter)) {
            return true;
        }

        writeFieldName(jsonWriter);
        boolean jsonb = jsonWriter.jsonb;
        if ((this.features & JSONWriter.Feature.BeanToArray.mask) != 0) {
            if (jsonb) {
                valueWriter.writeArrayMappingJSONB(jsonWriter, value, fieldName, fieldType, this.features);
            } else {
                valueWriter.writeArrayMapping(jsonWriter, value, fieldName, fieldType, this.features);
            }
        } else {
            if (jsonb) {
                valueWriter.writeJSONB(jsonWriter, value, fieldName, fieldType, this.features);
            } else {
                valueWriter.write(jsonWriter, value, fieldName, fieldType, this.features);
            }
        }

        if (refDetect) {
            jsonWriter.popPath(value);
        }
        return true;
    }

    protected final boolean writeWithUnwrapped(
            JSONWriter jsonWriter,
            Object value,
            long features,
            boolean refDetect,
            ObjectWriter valueWriter
    ) {
        if (value instanceof Map) {
            boolean jsonb = jsonWriter.jsonb;
            for (Map.Entry entry : (Iterable<Map.Entry>) ((Map) value).entrySet()) {
                String entryKey = entry.getKey().toString();
                Object entryValue = entry.getValue();
                if (entryValue == null) {
                    if ((features & WriteNulls.mask) == 0) {
                        continue;
                    }
                }

                jsonWriter.writeName(entryKey);
                if (!jsonb) {
                    jsonWriter.writeColon();
                }
                if (entryValue == null) {
                    jsonWriter.writeNull();
                } else {
                    Class<?> entryValueClass = entryValue.getClass();
                    ObjectWriter entryValueWriter = jsonWriter.getObjectWriter(entryValueClass);
                    entryValueWriter.write(jsonWriter, entryValue);
                }
            }

            if (refDetect) {
                jsonWriter.popPath(value);
            }
            return true;
        }

        if (valueWriter instanceof ObjectWriterAdapter) {
            ObjectWriterAdapter writerAdapter = (ObjectWriterAdapter) valueWriter;
            List<FieldWriter> fieldWriters = writerAdapter.fieldWriters;
            for (FieldWriter fieldWriter : fieldWriters) {
                fieldWriter.write(jsonWriter, value);
            }
            return true;
        }
        return false;
    }

    @Override
    public void writeValue(JSONWriter jsonWriter, T object) {
        Object value = getFieldValue(object);
        if (value == null) {
            jsonWriter.writeNull();
            return;
        }

        Class<?> valueClass = value.getClass();
        ObjectWriter valueWriter = resolveValueWriter(jsonWriter, valueClass);

        boolean refDetect = jsonWriter.isRefDetect(value);

        if (refDetect) {
            if (value == object) {
                jsonWriter.writeReference("..");
                return;
            }

            String refPath = jsonWriter.setPath(fieldName, value);
            if (refPath != null) {
                jsonWriter.writeReference(refPath);
                jsonWriter.popPath(value);
                return;
            }
        }

        if (jsonWriter.jsonb) {
            if (jsonWriter.isBeanToArray()) {
                valueWriter.writeArrayMappingJSONB(jsonWriter, value, fieldName, fieldClass, features);
            } else {
                valueWriter.writeJSONB(jsonWriter, value, fieldName, fieldClass, features);
            }
        } else {
            valueWriter.write(jsonWriter, value, fieldName, fieldClass, features);
        }

        if (refDetect) {
            jsonWriter.popPath(value);
        }
    }
}

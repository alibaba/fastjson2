package com.alibaba.fastjson2.writer;

import com.alibaba.fastjson2.JSONFactory;
import com.alibaba.fastjson2.JSONWriter;
import com.alibaba.fastjson2.PropertyNamingStrategy;
import com.alibaba.fastjson2.codec.BeanInfo;
import com.alibaba.fastjson2.codec.FieldInfo;
import com.alibaba.fastjson2.modules.ObjectCodecProvider;
import com.alibaba.fastjson2.modules.ObjectWriterAnnotationProcessor;
import com.alibaba.fastjson2.modules.ObjectWriterModule;
import com.alibaba.fastjson2.util.*;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.DecimalFormat;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * ObjectWriterProvider is responsible for providing and managing ObjectWriter instances
 * for serializing Java objects into JSON format. It handles object writer creation, caching,
 * type conversion, and various serialization features.
 *
 * <p>This provider supports various features including:
 * <ul>
 *   <li>Object writer caching for performance optimization</li>
 *   <li>Mixin support for modifying serialization behavior</li>
 *   <li>Module-based extensibility</li>
 *   <li>Custom type writer registration</li>
 *   <li>Property naming strategy configuration</li>
 * </ul>
 *
 * <p>Example usage:
 * <pre>
 * // Get default provider
 * ObjectWriterProvider provider = JSONFactory.getDefaultObjectWriterProvider();
 *
 * // Get object writer for a specific type
 * ObjectWriter&lt;User&gt; writer = provider.getObjectWriter(User.class);
 *
 * // Serialize object to JSON string
 * User user = new User(1, "John");
 * String jsonString = writer.toJSONString(user);
 *
 * // Register custom object writer
 * provider.register(User.class, new CustomUserWriter());
 * </pre>
 *
 * @since 2.0.0
 */
public class ObjectWriterProvider
        implements ObjectCodecProvider {
    static final int TYPE_INT32_MASK = 1 << 1;
    static final int TYPE_INT64_MASK = 1 << 2;
    static final int TYPE_DECIMAL_MASK = 1 << 3;
    static final int TYPE_DATE_MASK = 1 << 4;
    static final int TYPE_ENUM_MASK = 1 << 5;
    static final int NAME_COMPATIBLE_WITH_FILED = 1 << 6; // compatibleWithFieldName 1.x

    final ConcurrentMap<Type, ObjectWriter> cache = new ConcurrentHashMap<>();
    final ConcurrentMap<Type, ObjectWriter> cacheFieldBased = new ConcurrentHashMap<>();
    final ConcurrentMap<Type, ObjectWriter> cacheFieldNamesSorted = new ConcurrentHashMap<>();
    final ConcurrentMap<Type, ObjectWriter> cacheFieldNamesSortedFieldBased = new ConcurrentHashMap<>();

    /**
     * Makes the counterpart lookup, filter-link initialization and publication of a newly created writer one
     * step: a cache hit never sees a variant before the filters of its counterpart variant were applied to it,
     * and of two variants created concurrently the later one always finds the earlier. The creator runs outside
     * it, because it runs user code (default constructors, enum and class initializers) that may itself
     * serialize; hot cache-hit reads never take it.
     */
    private final Object createLock = new Object();
    final ConcurrentMap<Class, Class> mixInCache = new ConcurrentHashMap<>();
    final ObjectWriterCreator creator;
    final List<ObjectWriterModule> modules = new ArrayList<>();
    PropertyNamingStrategy namingStrategy;

    boolean disableReferenceDetect = JSONFactory.isDisableReferenceDetect();
    boolean disableListReferenceDetect;
    boolean disableArrayMapping = JSONFactory.isDisableArrayMapping();
    boolean disableJSONB = JSONFactory.isDisableJSONB();
    boolean disableAutoType = JSONFactory.isDisableAutoType();
    boolean skipTransient = JSONFactory.isDefaultSkipTransient();

    volatile long userDefineMask;
    boolean alphabetic = JSONFactory.isDefaultWriterAlphabetic();

    /**
     * Constructs an ObjectWriterProvider with default settings.
     */
    public ObjectWriterProvider() {
        this((PropertyNamingStrategy) null);
    }

    /**
     * Constructs an ObjectWriterProvider with the specified naming strategy.
     *
     * @param namingStrategy the property naming strategy to use
     */
    public ObjectWriterProvider(PropertyNamingStrategy namingStrategy) {
        init();

        ObjectWriterCreator creator = null;
        switch (JSONFactory.CREATOR) {
            case "reflect":
            case "lambda":
                creator = ObjectWriterCreator.INSTANCE;
                break;
            case "asm":
            default:
                try {
                    if (!JDKUtils.ANDROID && !JDKUtils.GRAAL) {
                        creator = ObjectWriterCreatorASM.INSTANCE;
                    }
                } catch (Throwable ignored) {
                    // ignored
                }
                if (creator == null) {
                    creator = ObjectWriterCreator.INSTANCE;
                }
                break;
        }
        this.creator = creator;
        this.namingStrategy = namingStrategy;
    }

    /**
     * Constructs an ObjectWriterProvider with the specified ObjectWriterCreator.
     *
     * @param creator the ObjectWriterCreator to use for creating ObjectWriter instances
     */
    public ObjectWriterProvider(ObjectWriterCreator creator) {
        init();
        this.creator = creator;
    }

    /**
     * Gets the property naming strategy used by this provider.
     *
     * @return the property naming strategy, or null if none is set
     */
    public PropertyNamingStrategy getNamingStrategy() {
        return namingStrategy;
    }

    /**
     * Sets whether to use compatible field name behavior.
     *
     * @param stat true to enable compatible field name behavior, false to disable
     * @deprecated only use compatible with fastjson 1.x
     */
    public void setCompatibleWithFieldName(boolean stat) {
        if (stat) {
            userDefineMask |= NAME_COMPATIBLE_WITH_FILED;
        } else {
            userDefineMask &= ~NAME_COMPATIBLE_WITH_FILED;
        }
    }

    /**
     * Sets the property naming strategy used by this provider.
     *
     * @param namingStrategy the property naming strategy to set
     */
    public void setNamingStrategy(PropertyNamingStrategy namingStrategy) {
        this.namingStrategy = namingStrategy;
    }

    /**
     * Registers a mixin mapping between a target class and a mixin source class.
     * Mixin allows modifying the serialization behavior of a class by applying
     * annotations from another class.
     *
     * @param target the target class to which the mixin will be applied
     * @param mixinSource the source class from which annotations will be copied, or null to remove the mixin
     */
    public void mixIn(Class target, Class mixinSource) {
        if (mixinSource == null) {
            mixInCache.remove(target);
        } else {
            mixInCache.put(target, mixinSource);
        }
        cache.remove(target);
        cacheFieldBased.remove(target);
        cacheFieldNamesSorted.remove(target);
        cacheFieldNamesSortedFieldBased.remove(target);
    }

    /**
     * Clears all mixin mappings.
     */
    public void cleanupMixIn() {
        mixInCache.clear();
    }

    /**
     * Gets the ObjectWriterCreator used by this provider. If a context-specific creator
     * is available, it will be returned; otherwise, the default creator for this provider
     * will be returned.
     *
     * @return the ObjectWriterCreator
     */
    public ObjectWriterCreator getCreator() {
        ObjectWriterCreator contextCreator = JSONFactory.getContextWriterCreator();
        if (contextCreator != null) {
            return contextCreator;
        }
        return creator;
    }

    /**
     * Registers an ObjectWriter for the specified type using the default field-based setting.
     *
     * @param type the type for which to register the ObjectWriter
     * @param objectWriter the ObjectWriter to register, or null to unregister
     * @return the previous ObjectWriter for the type, or null if there was no previous ObjectWriter
     */
    public ObjectWriter register(Type type, ObjectWriter objectWriter) {
        boolean fieldBased = (JSONFactory.getDefaultWriterFeatures() & JSONWriter.Feature.FieldBased.mask) != 0;
        return register(type, objectWriter, fieldBased);
    }

    /**
     * Registers an ObjectWriter for the specified type.
     *
     * @param type the type for which to register the ObjectWriter
     * @param objectWriter the ObjectWriter to register, or null to unregister
     * @param fieldBased whether the ObjectWriter is field-based
     * @return the previous ObjectWriter for the type, or null if there was no previous ObjectWriter
     */
    public ObjectWriter register(Type type, ObjectWriter objectWriter, boolean fieldBased) {
        if (type == Integer.class) {
            if (objectWriter == null || objectWriter == ObjectWriterImplInt32.INSTANCE) {
                userDefineMask &= ~TYPE_INT32_MASK;
            } else {
                userDefineMask |= TYPE_INT32_MASK;
            }
        } else if (type == Long.class || type == long.class) {
            if (objectWriter == null || objectWriter == ObjectWriterImplInt64.INSTANCE) {
                userDefineMask &= ~TYPE_INT64_MASK;
            } else {
                userDefineMask |= TYPE_INT64_MASK;
            }
        } else if (type == BigDecimal.class) {
            if (objectWriter == null || objectWriter == ObjectWriterImplBigDecimal.INSTANCE) {
                userDefineMask &= ~TYPE_DECIMAL_MASK;
            } else {
                userDefineMask |= TYPE_DECIMAL_MASK;
            }
        } else if (type == Date.class) {
            if (objectWriter == null || objectWriter == ObjectWriterImplDate.INSTANCE) {
                userDefineMask &= ~TYPE_DATE_MASK;
            } else {
                userDefineMask |= TYPE_DATE_MASK;
            }
        } else if (type == Enum.class) {
            if (objectWriter == null) {
                userDefineMask &= ~TYPE_ENUM_MASK;
            } else {
                userDefineMask |= TYPE_ENUM_MASK;
            }
        }

        ConcurrentMap<Type, ObjectWriter> cache = fieldBased ? this.cacheFieldBased : this.cache;
        ConcurrentMap<Type, ObjectWriter> sortedCache = cacheOf(fieldBased, true);

        if (objectWriter == null) {
            sortedCache.remove(type);
            return cache.remove(type);
        }

        sortedCache.put(type, sortedVariantOf(objectWriter));
        return cache.put(type, objectWriter);
    }

    /**
     * Returns the writer to serve the sorted variant of a registered writer. A plain bean adapter
     * (for example one built by {@code ObjectWriters.objectWriter(...)}) keeps the registered field
     * writers and filters and only changes the field order; any other writer, including adapter
     * subclasses with their own write logic and positional (BeanToArray) adapters, is honored as registered.
     */
    static ObjectWriter sortedVariantOf(ObjectWriter objectWriter) {
        if (!(objectWriter instanceof ObjectWriterAdapter) || !isPlainAdapter(objectWriter.getClass())) {
            return objectWriter;
        }
        ObjectWriterAdapter adapter = (ObjectWriterAdapter) objectWriter;
        if ((adapter.features & JSONWriter.Feature.BeanToArray.mask) != 0) {
            return objectWriter;
        }
        List<FieldWriter> sorted = new ArrayList<>(adapter.fieldWriters);
        Collections.sort(sorted);
        if (sorted.equals(adapter.fieldWriters)) {
            return objectWriter;
        }
        ObjectWriterAdapter variant = new ObjectWriterAdapter(adapter.objectClass, adapter.typeKey, adapter.typeName, adapter.features, sorted);
        adapter.linkSortedVariant(variant);
        return variant;
    }

    static final Set<Class<?>> PLAIN_ADAPTERS = new HashSet<>(Arrays.asList(
            ObjectWriterAdapter.class, ObjectWriter1.class, ObjectWriter2.class, ObjectWriter3.class,
            ObjectWriter4.class, ObjectWriter5.class, ObjectWriter6.class, ObjectWriter7.class,
            ObjectWriter8.class, ObjectWriter9.class, ObjectWriter10.class, ObjectWriter11.class,
            ObjectWriter12.class));

    /**
     * The anonymous creator's OWG_* adapters are plain bean adapters too: they share the standard
     * fieldWriters list with no custom write logic beyond the creator's baseline, so a sorted copy is
     * sound to rebuild for the sorted cell. Adapters carrying their own write logic are neither in
     * PLAIN_ADAPTERS nor named OWG_*, so they stay excluded.
     */
    static boolean isPlainAdapter(Class<?> clazz) {
        if (PLAIN_ADAPTERS.contains(clazz)) {
            return true;
        }
        String name = clazz.getName();
        return name.startsWith("com.alibaba.fastjson2.writer.OWG_");
    }

    /**
     * Registers an ObjectWriter for the specified type using method-based writing
     * if it is not already registered.
     *
     * @param type the type for which to register the ObjectWriter
     * @param objectWriter the ObjectWriter to register
     * @return the previous ObjectWriter for the type, or null if there was no previous ObjectWriter
     */
    public ObjectWriter registerIfAbsent(Type type, ObjectWriter objectWriter) {
        return registerIfAbsent(type, objectWriter, false);
    }

    /**
     * Registers an ObjectWriter for the specified type if it is not already registered.
     *
     * @param type the type for which to register the ObjectWriter
     * @param objectWriter the ObjectWriter to register
     * @param fieldBased whether the ObjectWriter is field-based
     * @return the previous ObjectWriter for the type, or null if there was no previous ObjectWriter
     */
    public ObjectWriter registerIfAbsent(Type type, ObjectWriter objectWriter, boolean fieldBased) {
        ConcurrentMap<Type, ObjectWriter> cache = fieldBased ? this.cacheFieldBased : this.cache;
        ObjectWriter previous = cache.putIfAbsent(type, objectWriter);
        if (previous == null) {
            cacheOf(fieldBased, true).put(type, sortedVariantOf(objectWriter));
        }
        return previous;
    }

    /**
     * Unregisters the ObjectWriter for the specified type using method-based writing.
     *
     * @param type the type for which to unregister the ObjectWriter
     * @return the unregistered ObjectWriter, or null if there was no ObjectWriter for the type
     */
    public ObjectWriter unregister(Type type) {
        return unregister(type, false);
    }

    /**
     * Unregisters the ObjectWriter for the specified type.
     *
     * @param type the type for which to unregister the ObjectWriter
     * @param fieldBased whether the ObjectWriter is field-based
     * @return the unregistered ObjectWriter, or null if there was no ObjectWriter for the type
     */
    public ObjectWriter unregister(Type type, boolean fieldBased) {
        ConcurrentMap<Type, ObjectWriter> cache = fieldBased ? this.cacheFieldBased : this.cache;
        cacheOf(fieldBased, true).remove(type);
        return cache.remove(type);
    }

    /**
     * Unregisters the specified ObjectWriter for the given type, but only if the currently
     * registered writer matches the specified writer.
     *
     * @param type the type for which to unregister the ObjectWriter
     * @param objectWriter the ObjectWriter to unregister
     * @return true if the ObjectWriter was unregistered, false otherwise
     */
    public boolean unregister(Type type, ObjectWriter objectWriter) {
        return unregister(type, objectWriter, false);
    }

    /**
     * Unregisters the specified ObjectWriter for the given type, but only if the currently
     * registered writer matches the specified writer.
     *
     * @param type the type for which to unregister the ObjectWriter
     * @param objectWriter the ObjectWriter to unregister
     * @param fieldBased whether the ObjectWriter is field-based
     * @return true if the ObjectWriter was unregistered, false otherwise
     */
    public boolean unregister(Type type, ObjectWriter objectWriter, boolean fieldBased) {
        ConcurrentMap<Type, ObjectWriter> cache = fieldBased ? this.cacheFieldBased : this.cache;
        if (cache.remove(type, objectWriter)) {
            // the sorted cell holds the registered writer or the variant derived from it
            cacheOf(fieldBased, true).remove(type);
            return true;
        }
        return false;
    }

    /**
     * Registers an ObjectWriterModule. If the module is already registered, this method
     * does nothing and returns false.
     *
     * @param module the module to register
     * @return true if the module was registered, false if it was already registered
     */
    public boolean register(ObjectWriterModule module) {
        for (int i = modules.size() - 1; i >= 0; i--) {
            if (modules.get(i) == module) {
                return false;
            }
        }

        module.init(this);

        modules.add(0, module);
        return true;
    }

    /**
     * Unregisters an ObjectWriterModule.
     *
     * @param module the module to unregister
     * @return true if the module was unregistered, false if it was not registered
     */
    public boolean unregister(ObjectWriterModule module) {
        return modules.remove(module);
    }

    /**
     * Gets the mixin source class for the specified target class.
     *
     * @param target the target class
     * @return the mixin source class, or null if no mixin is registered for the target
     */
    public Class getMixIn(Class target) {
        return mixInCache.get(target);
    }

    /**
     * Initializes this provider with the base module.
     */
    public void init() {
        modules.add(new ObjectWriterBaseModule(this));
    }

    /**
     * Gets the list of registered ObjectWriter modules.
     *
     * @return the list of modules
     */
    public List<ObjectWriterModule> getModules() {
        return modules;
    }

    /**
     * Gets field information for the specified field of a class.
     *
     * @param beanInfo the BeanInfo object to populate with bean information
     * @param fieldInfo the FieldInfo object to populate with field information
     * @param objectClass the class containing the field
     * @param field the field for which to get information
     */
    public void getFieldInfo(BeanInfo beanInfo, FieldInfo fieldInfo, Class objectClass, Field field) {
        for (int i = 0; i < modules.size(); i++) {
            ObjectWriterModule module = modules.get(i);
            ObjectWriterAnnotationProcessor annotationProcessor = module.getAnnotationProcessor();
            if (annotationProcessor == null) {
                continue;
            }
            annotationProcessor.getFieldInfo(beanInfo, fieldInfo, objectClass, field);
        }
    }

    /**
     * Gets field information for the specified method of a class.
     *
     * @param beanInfo the BeanInfo object to populate with bean information
     * @param fieldInfo the FieldInfo object to populate with field information
     * @param objectClass the class containing the method
     * @param method the method for which to get information
     */
    public void getFieldInfo(BeanInfo beanInfo, FieldInfo fieldInfo, Class objectClass, Method method) {
        for (int i = 0; i < modules.size(); i++) {
            ObjectWriterModule module = modules.get(i);
            ObjectWriterAnnotationProcessor annotationProcessor = module.getAnnotationProcessor();
            if (annotationProcessor == null) {
                continue;
            }
            annotationProcessor.getFieldInfo(beanInfo, fieldInfo, objectClass, method);
        }
    }

    /**
     * Gets bean information for the specified class by delegating to registered modules.
     *
     * @param beanInfo the BeanInfo object to populate with bean information
     * @param objectClass the class for which to get bean information
     */
    public void getBeanInfo(BeanInfo beanInfo, Class objectClass) {
        if (namingStrategy != null && namingStrategy != PropertyNamingStrategy.NeverUseThisValueExceptDefaultValue) {
            beanInfo.namingStrategy = namingStrategy.name();
        }

        for (int i = 0; i < modules.size(); i++) {
            ObjectWriterModule module = modules.get(i);
            ObjectWriterAnnotationProcessor annotationProcessor = module.getAnnotationProcessor();
            if (annotationProcessor == null) {
                continue;
            }
            annotationProcessor.getBeanInfo(beanInfo, objectClass);
        }
    }

    /**
     * Gets an ObjectWriter for the specified type with formatting.
     *
     * @param objectType the type for which to get an ObjectWriter
     * @param format the format string to use
     * @param locale the locale to use
     * @return the ObjectWriter for the specified type
     */
    public ObjectWriter getObjectWriter(Type objectType, String format, Locale locale) {
        // "string" is a sentinel (e.g. @JsonFormat(shape = STRING)), not a DecimalFormat pattern
        if ("string".equals(format)) {
            if (objectType == Double.class) {
                return ObjectWriterImplDouble.INSTANCE;
            }
            if (objectType == Float.class) {
                return ObjectWriterImplFloat.INSTANCE;
            }
            if (objectType == BigDecimal.class) {
                return ObjectWriterImplBigDecimal.INSTANCE;
            }
        }

        if (objectType == Double.class) {
            return new ObjectWriterImplDouble(new DecimalFormat(format));
        }

        if (objectType == Float.class) {
            return new ObjectWriterImplFloat(new DecimalFormat(format));
        }

        if (objectType == BigDecimal.class) {
            return new ObjectWriterImplBigDecimal(new DecimalFormat(format), null);
        }

        if (objectType == LocalDate.class) {
            return ObjectWriterImplLocalDate.of(format, null);
        }

        if (objectType == LocalDateTime.class) {
            return new ObjectWriterImplLocalDateTime(format, null);
        }

        if (objectType == LocalTime.class) {
            return new ObjectWriterImplLocalTime(format, null);
        }

        if (objectType == Date.class) {
            return new ObjectWriterImplDate(format, null);
        }

        if (objectType == OffsetDateTime.class) {
            return ObjectWriterImplOffsetDateTime.of(format, null);
        }

        if (objectType == ZonedDateTime.class) {
            return new ObjectWriterImplZonedDateTime(format, null);
        }

        return getObjectWriter(objectType);
    }

    /**
     * Gets an ObjectWriter for the specified class.
     *
     * @param objectClass the class for which to get an ObjectWriter
     * @return the ObjectWriter for the specified class
     */
    public ObjectWriter getObjectWriter(Class objectClass) {
        return getObjectWriter(objectClass, objectClass, false);
    }

    /**
     * Gets an ObjectWriter for the specified type and class.
     *
     * @param objectType the type for which to get an ObjectWriter
     * @param objectClass the class for which to get an ObjectWriter
     * @return the ObjectWriter for the specified type and class
     */
    public ObjectWriter getObjectWriter(Type objectType, Class objectClass) {
        return getObjectWriter(objectType, objectClass, false);
    }

    /**
     * Gets an ObjectWriter for the specified type.
     *
     * @param objectType the type for which to get an ObjectWriter
     * @return the ObjectWriter for the specified type
     */
    public ObjectWriter getObjectWriter(Type objectType) {
        Class objectClass = TypeUtils.getClass(objectType);
        return getObjectWriter(objectType, objectClass, false);
    }

    /**
     * Gets an ObjectWriter from the cache for the specified type and class.
     *
     * @param objectType the type for which to get an ObjectWriter
     * @param objectClass the class for which to get an ObjectWriter
     * @param fieldBased whether to use field-based writing
     * @return the ObjectWriter from the cache, or null if not found
     */
    public ObjectWriter getObjectWriterFromCache(Type objectType, Class objectClass, boolean fieldBased) {
        return fieldBased
                ? cacheFieldBased.get(objectType)
                : cache.get(objectType);
    }

    /**
     * Read-only lookup on the variant cell matching the feature word, computed with the same
     * fieldBased/sorted axes as {@link #getObjectWriter(Type, Class, long)}; never creates a writer.
     */
    ObjectWriter getObjectWriterFromCache(Type objectType, Class objectClass, long contextFeatures) {
        boolean fieldBased = (contextFeatures & JSONWriter.Feature.FieldBased.mask) != 0;
        boolean fieldNamesSorted = isFieldNamesSorted(contextFeatures);
        return cacheOf(fieldBased, fieldNamesSorted).get(objectType);
    }

    /**
     * Gets an ObjectWriter for the specified type, class, and format with field-based option.
     *
     * @param objectType the type for which to get an ObjectWriter
     * @param objectClass the class for which to get an ObjectWriter
     * @param format the format string to use
     * @param fieldBased whether to use field-based writing
     * @return the ObjectWriter for the specified type, class, and format
     */
    public ObjectWriter getObjectWriter(Type objectType, Class objectClass, String format, boolean fieldBased) {
        return getObjectWriter(objectType, objectClass, format,
                fieldBased ? JSONWriter.Feature.FieldBased.mask : 0);
    }

    /**
     * Gets an ObjectWriter for the specified type, class, format, and writer context features.
     *
     * @param objectType the type for which to get an ObjectWriter
     * @param objectClass the class for which to get an ObjectWriter
     * @param format the format string to use
     * @param contextFeatures writer context features, {@link JSONWriter.Feature#FieldBased}
     *        and {@link JSONWriter.Feature#SortFieldNamesAlphabetically} are honored
     * @return the ObjectWriter for the specified type, class, and format
     * @see JSONWriter.Feature#SortFieldNamesAlphabetically
     * @since 2.0.66
     */
    public ObjectWriter getObjectWriter(Type objectType, Class objectClass, String format, long contextFeatures) {
        ObjectWriter objectWriter = getObjectWriter(objectType, objectClass, contextFeatures);
        if (format != null) {
            if (objectType == LocalDateTime.class && objectWriter == ObjectWriterImplLocalDateTime.INSTANCE) {
                return ObjectWriterImplLocalDateTime.of(format, null);
            }
        }
        return objectWriter;
    }

    /**
     * Gets an ObjectWriter for the specified type, class, and field-based option.
     * If an ObjectWriter for the type is already cached, it will be returned directly.
     * Otherwise, a new ObjectWriter will be created and cached.
     *
     * @param objectType the type for which to get an ObjectWriter
     * @param objectClass the class for which to get an ObjectWriter
     * @param fieldBased whether to use field-based writing
     * @return the ObjectWriter for the specified type and class
     */
    public ObjectWriter getObjectWriter(Type objectType, Class objectClass, boolean fieldBased) {
        return getObjectWriter(objectType, objectClass,
                fieldBased ? JSONWriter.Feature.FieldBased.mask : 0);
    }

    /**
     * Gets an ObjectWriter for the specified type, class, and writer context features.
     * Writers created with {@link JSONWriter.Feature#SortFieldNamesAlphabetically} enabled are
     * cached separately from writers created without it, so a type can be written both sorted
     * and unsorted by different writer contexts.
     *
     * @param objectType the type for which to get an ObjectWriter
     * @param objectClass the class of objects to be serialized
     * @param contextFeatures writer context features, {@link JSONWriter.Feature#FieldBased}
     *        and {@link JSONWriter.Feature#SortFieldNamesAlphabetically} are honored
     * @return the ObjectWriter for the specified type and class
     * @see JSONWriter.Feature#SortFieldNamesAlphabetically
     * @since 2.0.66
     */
    public ObjectWriter getObjectWriter(Type objectType, Class objectClass, long contextFeatures) {
        boolean fieldBased = (contextFeatures & JSONWriter.Feature.FieldBased.mask) != 0;
        // BeanToArray output is positional, so it never takes the sorted writer variant
        boolean fieldNamesSorted = isFieldNamesSorted(contextFeatures);
        ConcurrentMap<Type, ObjectWriter> cache = cacheOf(fieldBased, fieldNamesSorted);
        ObjectWriter objectWriter = cache.get(objectType);
        return objectWriter != null
                ? objectWriter
                : getObjectWriterInternal(objectType, objectClass, contextFeatures, fieldBased, fieldNamesSorted);
    }

    ConcurrentMap<Type, ObjectWriter> cacheOf(boolean fieldBased, boolean fieldNamesSorted) {
        if (fieldNamesSorted) {
            return fieldBased ? cacheFieldNamesSortedFieldBased : cacheFieldNamesSorted;
        }
        return fieldBased ? cacheFieldBased : cache;
    }

    private ObjectWriter getObjectWriterInternal(Type objectType, Class objectClass, long contextFeatures, boolean fieldBased, boolean fieldNamesSorted) {
        Class superclass = objectClass.getSuperclass();
        if (!objectClass.isEnum()
                && superclass != null
                && superclass.isEnum()
        ) {
            return getObjectWriter(superclass, superclass, contextFeatures);
        }

        final String className = objectClass.getName();
        if (fieldBased) {
            if (superclass != null
                    && superclass != Object.class
                    && "com.google.protobuf.GeneratedMessageV3".equals(superclass.getName())) {
                fieldBased = false;
            } else {
                switch (className) {
                    case "springfox.documentation.spring.web.json.Json":
                    case "cn.hutool.json.JSONArray":
                    case "cn.hutool.json.JSONObject":
                    case "cn.hutool.core.map.CaseInsensitiveMap":
                    case "cn.hutool.core.map.CaseInsensitiveLinkedMap":
                        fieldBased = false;
                        break;
                    default:
                        break;
                }
            }
        } else {
            switch (className) {
                case "org.springframework.core.ResolvableType":
                    fieldBased = true;
                    break;
                default:
                    break;
            }
        }

        ObjectWriter objectWriter = cacheOf(fieldBased, fieldNamesSorted).get(objectType);

        if (objectWriter != null) {
            return objectWriter;
        }

        if (TypeUtils.isProxy(objectClass)) {
            Class<?> proxyTarget = superclass;
            if (proxyTarget == Object.class) {
                Class[] interfaces = objectClass.getInterfaces();
                for (Class<?> i : interfaces) {
                    if (!TypeUtils.isProxy(i)) {
                        proxyTarget = i;
                        break;
                    }
                }
            }
            if (objectClass == objectType) {
                objectType = proxyTarget;
            }
            objectClass = proxyTarget;
            if (fieldBased) {
                objectWriter = cacheOf(true, fieldNamesSorted).get(objectType);
                if (objectWriter == null) {
                    objectWriter = cacheOf(false, fieldNamesSorted).get(objectType);
                }
                if (objectWriter == null) {
                    // proxies degrade to method-based discovery on both axes, so the natural and
                    // sorted cells never hold writers with different property sets for one target
                    fieldBased = false;
                }
            } else {
                objectWriter = cacheOf(false, fieldNamesSorted).get(objectType);
            }
            if (objectWriter != null) {
                return objectWriter;
            }
        }

        boolean useModules = true;
        if (fieldBased) {
            if (Iterable.class.isAssignableFrom(objectClass)
                    && !Collection.class.isAssignableFrom(objectClass)) {
                useModules = false;
            }
        }

        if (useModules) {
            for (int i = 0; i < modules.size(); i++) {
                ObjectWriterModule module = modules.get(i);
                objectWriter = module.getObjectWriter(objectType, objectClass);
                if (objectWriter != null) {
                    if (fieldNamesSorted) {
                        // module-provided bean writers must not leave the sorted cell natural either
                        objectWriter = sortedVariantOf(objectWriter);
                    }
                    synchronized (createLock) {
                        // the same lookup+link+publish discipline as the creator path: a module that
                        // builds a fresh instance per call must still link to a cached counterpart,
                        // so filter installation on one variant reaches the other
                        ObjectWriter existing = cacheOf(fieldBased, fieldNamesSorted).get(objectType);
                        if (existing != null) {
                            objectWriter = existing;
                        } else {
                            linkSortedVariant(objectType, fieldBased, fieldNamesSorted, objectWriter);
                            ObjectWriter previous = cacheOf(fieldBased, fieldNamesSorted).putIfAbsent(objectType, objectWriter);
                            if (previous != null) {
                                objectWriter = previous;
                            }
                        }
                    }
                    return objectWriter;
                }
            }
        }

        if (org.w3c.dom.Node.class.isAssignableFrom(objectClass)) {
            return ObjectWriterImplXmlNode.INSTANCE;
        }

        switch (className) {
            case "com.google.common.collect.HashMultimap":
            case "com.google.common.collect.LinkedListMultimap":
            case "com.google.common.collect.LinkedHashMultimap":
            case "com.google.common.collect.ArrayListMultimap":
            case "com.google.common.collect.TreeMultimap":
                objectWriter = GuavaSupport.createAsMapWriter(objectClass);
                break;
            case "com.google.common.collect.AbstractMapBasedMultimap$RandomAccessWrappedList":
                objectWriter = ObjectWriterImplList.INSTANCE;
                break;
            case "com.alibaba.fastjson.JSONObject":
                objectWriter = ObjectWriterImplMap.of(objectClass);
                break;
            case "android.net.Uri$OpaqueUri":
            case "android.net.Uri$HierarchicalUri":
            case "android.net.Uri$StringUri":
                objectWriter = ObjectWriterImplToString.INSTANCE;
                break;
            case "com.clickhouse.data.value.UnsignedLong":
                objectWriter = new ObjectWriterImplToString(true);
            default:
                break;
        }

        if (objectWriter != null) {
            // special-name publication paths must not leave the sorted cell served a writer that
            // never honored the sort axis; plain adapters get a rebuilt sorted variant as elsewhere
            if (fieldNamesSorted) {
                objectWriter = sortedVariantOf(objectWriter);
            }
            synchronized (createLock) {
                ObjectWriter existing = cacheOf(fieldBased, fieldNamesSorted).get(objectType);
                if (existing != null) {
                    objectWriter = existing;
                } else {
                    linkSortedVariant(objectType, fieldBased, fieldNamesSorted, objectWriter);
                    ObjectWriter previous = cacheOf(fieldBased, fieldNamesSorted).putIfAbsent(objectType, objectWriter);
                    if (previous != null) {
                        objectWriter = previous;
                    }
                }
            }
            return objectWriter;
        }

        if (objectWriter == null
                && (!fieldBased)
                && Map.class.isAssignableFrom(objectClass)
                && BeanUtils.isExtendedMap(objectClass)) {
            return ObjectWriterImplMap.of(objectClass);
        }

        if (objectWriter == null) {
            ObjectWriterCreator creator = getCreator();
            objectWriter = creator.createObjectWriter(
                    objectClass,
                    (fieldBased ? JSONWriter.Feature.FieldBased.mask : 0)
                            | (fieldNamesSorted ? JSONWriter.Feature.SortFieldNamesAlphabetically.mask : 0),
                    this
            );
            synchronized (createLock) {
                // double-check inside the lock: a creator that races another loses only the building
                // cost, not a redundant generated class published into the same cell (R2-20)
                ObjectWriter existing = cacheOf(fieldBased, fieldNamesSorted).get(objectType);
                if (existing != null) {
                    objectWriter = existing;
                } else {
                    // link before publication: a cache hit by another thread must never see the writer
                    // without the filters its counterpart variant carries
                    linkSortedVariant(objectType, fieldBased, fieldNamesSorted, objectWriter);
                    ObjectWriter previous = cacheOf(fieldBased, fieldNamesSorted).putIfAbsent(objectType, objectWriter);
                    if (previous != null) {
                        objectWriter = previous;
                    }
                }
            }
        }
        return objectWriter;
    }

    /**
     * Links a newly created bean writer with the other field-order variant of the same type, so a filter set on
     * the natural writer (for example by {@code JSON.register(Class, Filter)}) also applies to the sorted one.
     * Called under {@code createLock}, so whichever variant is published second is linked before it is visible.
     */
    private void linkSortedVariant(Type objectType, boolean fieldBased, boolean fieldNamesSorted, ObjectWriter objectWriter) {
        ObjectWriter other = cacheOf(fieldBased, !fieldNamesSorted).get(objectType);
        ObjectWriter natural = fieldNamesSorted ? other : objectWriter;
        ObjectWriter sorted = fieldNamesSorted ? objectWriter : other;
        if (natural instanceof ObjectWriterAdapter && sorted instanceof ObjectWriterAdapter) {
            ((ObjectWriterAdapter) natural).linkSortedVariant((ObjectWriterAdapter) sorted);
        }
    }

    /**
     * The variant axis every sorted-cell decision shares: a word selects the sorted variant only
     * when SortFieldNamesAlphabetically is set and BeanToArray is not — positional output never sorts.
     */
    static boolean isFieldNamesSorted(long contextFeatures) {
        return (contextFeatures & (
                JSONWriter.Feature.SortFieldNamesAlphabetically.mask | JSONWriter.Feature.BeanToArray.mask))
                == JSONWriter.Feature.SortFieldNamesAlphabetically.mask;
    }

    static final int ENUM = 0x00004000;
    static final int[] PRIMITIVE_HASH_CODES;
    static final int[] NOT_REFERENCES_TYPE_HASH_CODES;

    static {
        Class<?>[] classes = new Class[]{
                boolean.class,
                Boolean.class,
                Character.class,
                char.class,
                Byte.class,
                byte.class,
                Short.class,
                short.class,
                Integer.class,
                int.class,
                Long.class,
                long.class,
                Float.class,
                float.class,
                Double.class,
                double.class,
                BigInteger.class,
                BigDecimal.class,
                String.class,
                java.util.Currency.class,
                java.util.Date.class,
                java.util.Calendar.class,
                java.util.UUID.class,
                java.util.Locale.class,
                java.time.LocalTime.class,
                java.time.LocalDate.class,
                java.time.LocalDateTime.class,
                java.time.Instant.class,
                java.time.ZoneId.class,
                java.time.ZonedDateTime.class,
                java.time.OffsetDateTime.class,
                java.time.OffsetTime.class,
                AtomicInteger.class,
                AtomicLong.class,
                String.class,
                StackTraceElement.class,
                Collections.emptyList().getClass(),
                Collections.emptyMap().getClass(),
                Collections.emptySet().getClass()
        };

        int[] codes = new int[classes.length];
        for (int i = 0; i < classes.length; i++) {
            codes[i] = System.identityHashCode(classes[i]);
        }
        Arrays.sort(codes);
        PRIMITIVE_HASH_CODES = codes;

        int[] codes2 = Arrays.copyOf(codes, codes.length + 3);
        codes2[codes2.length - 1] = System.identityHashCode(Class.class);
        codes2[codes2.length - 2] = System.identityHashCode(int[].class);
        codes2[codes2.length - 3] = System.identityHashCode(long[].class);
        Arrays.sort(codes2);
        NOT_REFERENCES_TYPE_HASH_CODES = codes2;
    }

    /**
     * Checks if the specified class is a primitive type or an enum.
     *
     * @param clazz the class to check
     * @return true if the class is a primitive type or an enum, false otherwise
     */
    public static boolean isPrimitiveOrEnum(final Class<?> clazz) {
        return Arrays.binarySearch(PRIMITIVE_HASH_CODES, System.identityHashCode(clazz)) >= 0
                || ((clazz.getModifiers() & ENUM) != 0 && clazz.getSuperclass() == Enum.class);
    }

    /**
     * Checks if the specified class is a type that should not have reference detection.
     * <p>
     * The lookup is a binarySearch over the static identity-hash table plus the enum check. The
     * answer must stay a pure function of the class: the path push and pop sites, and the
     * collection element sites, all have to agree, or the path stack drifts a level and every
     * later path (and emitted {@code $ref}) is wrong (see Issue7795).
     *
     * @param clazz the class to check
     * @return true if the class should not have reference detection, false otherwise
     */
    public static boolean isNotReferenceDetect(final Class<?> clazz) {
        return Arrays.binarySearch(NOT_REFERENCES_TYPE_HASH_CODES, System.identityHashCode(clazz)) >= 0
                || ((clazz.getModifiers() & ENUM) != 0 && clazz.getSuperclass() == Enum.class);
    }

    /**
     * Checks whether reference detection is disabled for the specified {@link java.util.Collection}
     * type under this provider's configuration.
     *
     * @param clazz the class to check
     * @return true if collection reference detection is disabled for the class, false otherwise
     */
    public boolean isDisableListReferenceDetect(Class<?> clazz) {
        return disableListReferenceDetect && Collection.class.isAssignableFrom(clazz);
    }

    /**
     * Clears all cached ObjectWriters and mixin mappings.
     *
     * @since 2.0.53
     */
    public void clear() {
        mixInCache.clear();
        cache.clear();
        cacheFieldBased.clear();
        cacheFieldNamesSorted.clear();
        cacheFieldNamesSortedFieldBased.clear();
    }

    /**
     * Cleans up cached ObjectWriters and mixin mappings associated with the specified class.
     *
     * @param objectClass the class for which to clean up cached ObjectWriters
     */
    public void cleanup(Class objectClass) {
        mixInCache.remove(objectClass);
        cache.remove(objectClass);
        cacheFieldBased.remove(objectClass);
        cacheFieldNamesSorted.remove(objectClass);
        cacheFieldNamesSortedFieldBased.remove(objectClass);

        BeanUtils.cleanupCache(objectClass);
    }

    static boolean match(Type objectType, ObjectWriter objectWriter, ClassLoader classLoader, IdentityHashMap<ObjectWriter, Object> checkedMap) {
        Class<?> objectClass = TypeUtils.getClass(objectType);
        if (objectClass != null && objectClass.getClassLoader() == classLoader) {
            return true;
        }

        if (checkedMap.containsKey(objectWriter)) {
            return false;
        }

        if (objectWriter instanceof ObjectWriterImplMap) {
            ObjectWriterImplMap mapTyped = (ObjectWriterImplMap) objectWriter;
            Class valueClass = TypeUtils.getClass(mapTyped.valueType);
            if (valueClass != null && valueClass.getClassLoader() == classLoader) {
                return true;
            }
            Class keyClass = TypeUtils.getClass(mapTyped.keyType);
            return keyClass != null && keyClass.getClassLoader() == classLoader;
        } else if (objectWriter instanceof ObjectWriterImplCollection) {
            Class itemClass = TypeUtils.getClass(((ObjectWriterImplCollection) objectWriter).itemType);
            return itemClass != null && itemClass.getClassLoader() == classLoader;
        } else if (objectWriter instanceof ObjectWriterImplOptional) {
            Class itemClass = TypeUtils.getClass(((ObjectWriterImplOptional) objectWriter).valueType);
            return itemClass != null && itemClass.getClassLoader() == classLoader;
        } else if (objectWriter instanceof ObjectWriterAdapter) {
            checkedMap.put(objectWriter, null);
            List<FieldWriter> fieldWriters = ((ObjectWriterAdapter<?>) objectWriter).fieldWriters;
            for (int i = 0; i < fieldWriters.size(); i++) {
                FieldWriter fieldWriter = fieldWriters.get(i);
                if (fieldWriter instanceof FieldWriterObject) {
                    ObjectWriter initObjectWriter = ((FieldWriterObject<?>) fieldWriter).initObjectWriter;
                    if (match(null, initObjectWriter, classLoader, checkedMap)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    /**
     * Cleans up cached ObjectWriters associated with the specified ClassLoader.
     * This method removes all cached writers that are related to classes loaded
     * by the given ClassLoader.
     *
     * @param classLoader the ClassLoader for which to clean up cached ObjectWriters
     */
    public void cleanup(ClassLoader classLoader) {
        mixInCache.entrySet().removeIf
                (entry -> entry.getKey().getClassLoader() == classLoader
                );

        // the memo records "examined", not the verdict, so it must not be shared across sweeps:
        // a writer evicted from one cell would otherwise be reported non-matching by later sweeps
        // and stay alive in another cell
        IdentityHashMap<ObjectWriter, Object> checkedMapCache = new IdentityHashMap();
        cache.entrySet().removeIf(
                entry -> match(entry.getKey(), entry.getValue(), classLoader, checkedMapCache)
        );

        IdentityHashMap<ObjectWriter, Object> checkedMapFieldBased = new IdentityHashMap();
        cacheFieldBased.entrySet().removeIf(
                entry -> match(entry.getKey(), entry.getValue(), classLoader, checkedMapFieldBased)
        );

        IdentityHashMap<ObjectWriter, Object> checkedMapSorted = new IdentityHashMap();
        cacheFieldNamesSorted.entrySet().removeIf(
                entry -> match(entry.getKey(), entry.getValue(), classLoader, checkedMapSorted)
        );

        IdentityHashMap<ObjectWriter, Object> checkedMapSortedFieldBased = new IdentityHashMap();
        cacheFieldNamesSortedFieldBased.entrySet().removeIf(
                entry -> match(entry.getKey(), entry.getValue(), classLoader, checkedMapSortedFieldBased)
        );

        BeanUtils.cleanupCache(classLoader);
    }

    /**
     * Checks if reference detection is disabled.
     *
     * @return true if reference detection is disabled, false otherwise
     */
    public boolean isDisableReferenceDetect() {
        return disableReferenceDetect;
    }

    /**
     * Checks whether reference detection is disabled for {@link java.util.Collection} values.
     *
     * @return true if collection reference detection is disabled, false otherwise
     */
    public boolean isDisableListReferenceDetect() {
        return disableListReferenceDetect;
    }

    /**
     * Checks if auto-type support is disabled.
     *
     * @return true if auto-type support is disabled, false otherwise
     */
    public boolean isDisableAutoType() {
        return disableAutoType;
    }

    /**
     * Checks if JSONB support is disabled.
     *
     * @return true if JSONB support is disabled, false otherwise
     */
    public boolean isDisableJSONB() {
        return disableJSONB;
    }

    /**
     * Checks if array mapping is disabled.
     *
     * @return true if array mapping is disabled, false otherwise
     */
    public boolean isDisableArrayMapping() {
        return disableArrayMapping;
    }

    /**
     * Sets whether reference detection is disabled.
     *
     * @param disableReferenceDetect true to disable reference detection, false to enable it
     */
    public void setDisableReferenceDetect(boolean disableReferenceDetect) {
        this.disableReferenceDetect = disableReferenceDetect;
    }

    /**
     * Sets whether reference detection is disabled for {@link java.util.Collection} values.
     * The default is {@code false}.
     *
     * @param disableListReferenceDetect true to disable collection reference detection, false to enable it
     */
    public void setDisableListReferenceDetect(boolean disableListReferenceDetect) {
        this.disableListReferenceDetect = disableListReferenceDetect;
    }

    /**
     * Sets whether array mapping is disabled.
     *
     * @param disableArrayMapping true to disable array mapping, false to enable it
     */
    public void setDisableArrayMapping(boolean disableArrayMapping) {
        this.disableArrayMapping = disableArrayMapping;
    }

    /**
     * Sets whether JSONB support is disabled.
     *
     * @param disableJSONB true to disable JSONB support, false to enable it
     */
    public void setDisableJSONB(boolean disableJSONB) {
        this.disableJSONB = disableJSONB;
    }

    /**
     * Sets whether auto-type support is disabled.
     *
     * @param disableAutoType true to disable auto-type support, false to enable it
     */
    public void setDisableAutoType(boolean disableAutoType) {
        this.disableAutoType = disableAutoType;
    }

    /**
     * Checks if alphabetic ordering is enabled.
     *
     * @return true if alphabetic ordering is enabled, false otherwise
     */
    public boolean isAlphabetic() {
        return alphabetic;
    }

    /**
     * Sets whether alphabetic ordering is enabled.
     *
     * @param alphabetic true to enable alphabetic ordering, false to disable it
     */
    public void setAlphabetic(boolean alphabetic) {
        this.alphabetic = alphabetic;
    }

    /**
     * Checks if transient fields should be skipped.
     *
     * @return true if transient fields should be skipped, false otherwise
     */
    public boolean isSkipTransient() {
        return skipTransient;
    }

    /**
     * Sets whether transient fields should be skipped.
     *
     * @param skipTransient true to skip transient fields, false to include them
     */
    public void setSkipTransient(boolean skipTransient) {
        this.skipTransient = skipTransient;
    }

    /**
     * Creates a new BeanInfo instance.
     *
     * @return a new BeanInfo instance
     */
    protected BeanInfo createBeanInfo() {
        return new BeanInfo(this);
    }

    /**
     * Configure the Enum classes as a JavaBean
     * @since 2.0.55
     * @param enumClasses enum classes
     */
    @SuppressWarnings("rawtypes")
    @SafeVarargs
    public final void configEnumAsJavaBean(Class<? extends Enum>... enumClasses) {
        for (Class<? extends Enum> enumClass : enumClasses) {
            register(enumClass, getCreator().createObjectWriter(enumClass));
        }
    }
}

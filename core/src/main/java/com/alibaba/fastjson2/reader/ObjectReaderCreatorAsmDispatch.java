package com.alibaba.fastjson2.reader;

import com.alibaba.fastjson2.util.JDKUtils;

import java.lang.reflect.Type;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ObjectReaderCreatorAsmDispatch dispatches ObjectReader creation by the ClassLoader of the target class.
 * <p>
 * ASM generated readers reference the target class directly, so a generated class can only be used for
 * classes that are visible from the ClassLoader that defined it. When the target class is loaded by
 * another ClassLoader (OSGi, multiple web applications in one JVM, hot deployment, ...), the reader must
 * be generated with a {@link com.alibaba.fastjson2.util.DynamicClassLoader} whose parent chain contains
 * that ClassLoader.
 * </p>
 *
 * <p>Dispatch rules:</p>
 * <ol>
 *   <li>If the ClassLoader of the default {@link ObjectReaderCreatorASM} can find the target class,
 *       the default creator is used, so the common case keeps the exact same behavior as {@code asm}.</li>
 *   <li>Otherwise a creator is created for the ClassLoader of the target class and cached, one per
 *       ClassLoader.</li>
 * </ol>
 *
 * <p>The cache holds strong references to ClassLoaders, which prevents them from being unloaded.
 * Call {@link #cleanup(ClassLoader)} when a ClassLoader is no longer used (for example when a web
 * application is undeployed), or {@link #cleanupAll()} to drop all cached creators.</p>
 *
 * <p>The creator is enabled with {@code fastjson2.creator=dispatch}.</p>
 *
 * @since 2.0.67
 */
public class ObjectReaderCreatorAsmDispatch
        extends ObjectReaderCreator {
    private static volatile ObjectReaderCreatorAsmDispatch instance;

    /**
     * The default ASM creator, used when the target class is visible from the default DynamicClassLoader.
     */
    protected final ObjectReaderCreatorASM defaultCreator;

    /**
     * Cached creator per external ClassLoader.
     */
    protected final Map<ClassLoader, ObjectReaderCreatorASM> creatorCache = new ConcurrentHashMap<>();

    private ObjectReaderCreatorAsmDispatch(ObjectReaderCreatorASM defaultCreator) {
        this.defaultCreator = defaultCreator;
    }

    /**
     * Returns the singleton instance.
     *
     * @return the singleton, or null when ASM is not available (Android, GraalVM)
     */
    public static ObjectReaderCreatorAsmDispatch getInstance() {
        ObjectReaderCreatorAsmDispatch creator = instance;
        if (creator != null) {
            return creator;
        }

        synchronized (ObjectReaderCreatorAsmDispatch.class) {
            creator = instance;
            if (creator == null && !JDKUtils.ANDROID && !JDKUtils.GRAAL) {
                creator = new ObjectReaderCreatorAsmDispatch(ObjectReaderCreatorASM.INSTANCE);
                instance = creator;
            }
            return creator;
        }
    }

    /**
     * Clears cached creators for the specified ClassLoader.
     *
     * @param classLoader the ClassLoader to clean up, or null to clean up all cached creators
     */
    public void cleanup(ClassLoader classLoader) {
        if (classLoader == null) {
            creatorCache.clear();
        } else {
            creatorCache.remove(classLoader);
        }
    }

    /**
     * Clears all cached creators.
     */
    public void cleanupAll() {
        creatorCache.clear();
    }

    /**
     * Returns the number of cached per-ClassLoader creators.
     *
     * @return number of cached creators
     */
    public int getCachedCreatorCount() {
        return creatorCache.size();
    }

    /**
     * Resolves the creator to use for the specified target class.
     *
     * @param targetClass the target class
     * @return the default creator when the target class is visible from it, otherwise a cached
     * creator bound to the ClassLoader of the target class
     */
    protected ObjectReaderCreator resolveCreator(Class targetClass) {
        if (targetClass == null) {
            return defaultCreator;
        }

        ClassLoader targetClassLoader = targetClass.getClassLoader();
        if (targetClassLoader == null) {
            // bootstrap classes are always visible
            return defaultCreator;
        }

        if (!defaultCreator.classLoader.isExternalClass(targetClass)) {
            return defaultCreator;
        }

        return creatorCache.computeIfAbsent(targetClassLoader, ObjectReaderCreatorASM::new);
    }

    @Override
    public <T> ObjectReader<T> createObjectReader(
            Class<T> objectClass,
            Type objectType,
            boolean fieldBased,
            ObjectReaderProvider provider
    ) {
        ObjectReaderCreator creator = resolveCreator(objectClass);
        if (creator == defaultCreator) {
            return defaultCreator.createObjectReader(objectClass, objectType, fieldBased, provider);
        }

        try {
            return creator.createObjectReader(objectClass, objectType, fieldBased, provider);
        } catch (Throwable error) {
            // the dedicated creator failed, fall back to the default one, which handles external classes
            // with the reflection based readers
            return defaultCreator.createObjectReader(objectClass, objectType, fieldBased, provider);
        }
    }
}

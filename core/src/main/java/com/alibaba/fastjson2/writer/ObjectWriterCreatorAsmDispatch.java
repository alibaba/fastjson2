package com.alibaba.fastjson2.writer;

import com.alibaba.fastjson2.util.JDKUtils;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ObjectWriterCreatorAsmDispatch dispatches ObjectWriter creation by the ClassLoader of the target class.
 * <p>
 * ASM generated writers reference the target class directly, so a generated class can only be used for
 * classes that are visible from the ClassLoader that defined it. When the target class is loaded by
 * another ClassLoader (OSGi, multiple web applications in one JVM, hot deployment, ...), the writer must
 * be generated with a {@link DynamicClassLoader} whose parent chain contains that ClassLoader.
 * </p>
 *
 * <p>Dispatch rules:</p>
 * <ol>
 *   <li>If the ClassLoader of the default {@link ObjectWriterCreatorASM} can find the target class,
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
public class ObjectWriterCreatorAsmDispatch
        extends ObjectWriterCreator {
    private static volatile ObjectWriterCreatorAsmDispatch instance;

    /**
     * The default ASM creator, used when the target class is visible from the default DynamicClassLoader.
     */
    protected final ObjectWriterCreatorASM defaultCreator;

    /**
     * Cached creator per external ClassLoader.
     */
    protected final Map<ClassLoader, ObjectWriterCreatorASM> creatorCache = new ConcurrentHashMap<>();

    private ObjectWriterCreatorAsmDispatch(ObjectWriterCreatorASM defaultCreator) {
        this.defaultCreator = defaultCreator;
    }

    /**
     * Returns the singleton instance.
     *
     * @return the singleton, or null when ASM is not available (Android, GraalVM)
     */
    public static ObjectWriterCreatorAsmDispatch getInstance() {
        ObjectWriterCreatorAsmDispatch creator = instance;
        if (creator != null) {
            return creator;
        }

        synchronized (ObjectWriterCreatorAsmDispatch.class) {
            creator = instance;
            if (creator == null && !JDKUtils.ANDROID && !JDKUtils.GRAAL) {
                creator = new ObjectWriterCreatorAsmDispatch(ObjectWriterCreatorASM.INSTANCE);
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
    protected ObjectWriterCreator resolveCreator(Class targetClass) {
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

        return creatorCache.computeIfAbsent(targetClassLoader, ObjectWriterCreatorASM::new);
    }

    @Override
    public ObjectWriter createObjectWriter(
            Class objectClass,
            long features,
            ObjectWriterProvider provider
    ) {
        ObjectWriterCreator creator = resolveCreator(objectClass);
        if (creator == defaultCreator) {
            return defaultCreator.createObjectWriter(objectClass, features, provider);
        }

        try {
            return creator.createObjectWriter(objectClass, features, provider);
        } catch (Throwable error) {
            // the dedicated creator failed, fall back to the default one, which handles external classes
            // with the reflection based writers
            return defaultCreator.createObjectWriter(objectClass, features, provider);
        }
    }
}

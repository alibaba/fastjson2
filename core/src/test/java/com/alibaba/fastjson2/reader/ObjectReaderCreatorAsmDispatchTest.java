package com.alibaba.fastjson2.reader;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONFactory;
import org.apache.commons.io.IOUtils;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@Tag("reader")
public class ObjectReaderCreatorAsmDispatchTest {
    @Test
    public void resolveDefault() {
        ObjectReaderCreatorAsmDispatch dispatch = ObjectReaderCreatorAsmDispatch.getInstance();
        assumeTrue(dispatch != null);

        assertSame(ObjectReaderCreatorASM.INSTANCE, dispatch.resolveCreator(null));
        assertSame(ObjectReaderCreatorASM.INSTANCE, dispatch.resolveCreator(String.class));
        assertEquals(0, dispatch.getCachedCreatorCount());
    }

    @Test
    public void resolveExternalClass() throws Exception {
        ObjectReaderCreatorAsmDispatch dispatch = ObjectReaderCreatorAsmDispatch.getInstance();
        assumeTrue(dispatch != null);

        try {
            ExtClassLoader classLoader = new ExtClassLoader();
            Class<?> objectClass = classLoader.loadClass("external.VO");

            ObjectReaderCreator creator = dispatch.resolveCreator(objectClass);
            assertNotNull(creator);
            assertNotSame(ObjectReaderCreatorASM.INSTANCE, creator);
            assertTrue(creator instanceof ObjectReaderCreatorASM);
            assertSame(creator, dispatch.resolveCreator(objectClass));
            assertEquals(1, dispatch.getCachedCreatorCount());

            dispatch.cleanup(classLoader);
            assertEquals(0, dispatch.getCachedCreatorCount());
        } finally {
            dispatch.cleanupAll();
        }
    }

    @Test
    public void readExternalClass() throws Exception {
        ObjectReaderCreatorAsmDispatch dispatch = ObjectReaderCreatorAsmDispatch.getInstance();
        assumeTrue(dispatch != null);

        ExtClassLoader classLoader = new ExtClassLoader();
        try {
            JSONFactory.setContextReaderCreator(dispatch);

            Class<?> objectClass = classLoader.loadClass("external.VO");
            Object object = JSON.parseObject("{\"id\":101,\"name\":\"jobs\"}", objectClass);
            assertNotNull(object);
            assertEquals(101, objectClass.getMethod("getId").invoke(object));
            assertEquals("jobs", objectClass.getMethod("getName").invoke(object));
        } finally {
            JSONFactory.setContextReaderCreator(null);
            dispatch.cleanup(classLoader);
        }
    }

    public static class ExtClassLoader
            extends ClassLoader {
        public ExtClassLoader() throws Exception {
            super(Thread.currentThread().getContextClassLoader());

            byte[] bytes;
            try (InputStream is = Thread.currentThread().getContextClassLoader().getResourceAsStream("external/VO.clazz")) {
                bytes = IOUtils.toByteArray(is);
            }
            super.defineClass("external.VO", bytes, 0, bytes.length);
        }
    }
}

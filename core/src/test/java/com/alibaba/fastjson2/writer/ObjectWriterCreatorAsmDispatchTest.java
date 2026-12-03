package com.alibaba.fastjson2.writer;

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

@Tag("writer")
public class ObjectWriterCreatorAsmDispatchTest {
    @Test
    public void resolveDefault() {
        ObjectWriterCreatorAsmDispatch dispatch = ObjectWriterCreatorAsmDispatch.getInstance();
        assumeTrue(dispatch != null);

        assertSame(ObjectWriterCreatorASM.INSTANCE, dispatch.resolveCreator(null));
        assertSame(ObjectWriterCreatorASM.INSTANCE, dispatch.resolveCreator(String.class));
        assertEquals(0, dispatch.getCachedCreatorCount());
    }

    @Test
    public void resolveExternalClass() throws Exception {
        ObjectWriterCreatorAsmDispatch dispatch = ObjectWriterCreatorAsmDispatch.getInstance();
        assumeTrue(dispatch != null);

        try {
            ExtClassLoader classLoader = new ExtClassLoader();
            Class<?> objectClass = classLoader.loadClass("external.VO");

            ObjectWriterCreator creator = dispatch.resolveCreator(objectClass);
            assertNotNull(creator);
            assertNotSame(ObjectWriterCreatorASM.INSTANCE, creator);
            assertTrue(creator instanceof ObjectWriterCreatorASM);
            assertSame(creator, dispatch.resolveCreator(objectClass));
            assertEquals(1, dispatch.getCachedCreatorCount());

            dispatch.cleanup(classLoader);
            assertEquals(0, dispatch.getCachedCreatorCount());
        } finally {
            dispatch.cleanupAll();
        }
    }

    @Test
    public void writeExternalClass() throws Exception {
        ObjectWriterCreatorAsmDispatch dispatch = ObjectWriterCreatorAsmDispatch.getInstance();
        assumeTrue(dispatch != null);

        ExtClassLoader classLoader = new ExtClassLoader();
        try {
            JSONFactory.setContextWriterCreator(dispatch);

            Class<?> objectClass = classLoader.loadClass("external.VO");
            Object object = objectClass.newInstance();
            objectClass.getMethod("setName", String.class).invoke(object, "jobs");

            String text = JSON.toJSONString(object);
            assertTrue(text.contains("\"name\":\"jobs\""), text);
        } finally {
            JSONFactory.setContextWriterCreator(null);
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

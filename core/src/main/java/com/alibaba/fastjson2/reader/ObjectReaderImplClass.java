package com.alibaba.fastjson2.reader;

import com.alibaba.fastjson2.JSONB;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONReader;
import com.alibaba.fastjson2.util.Fnv;
import com.alibaba.fastjson2.util.JDKUtils;
import com.alibaba.fastjson2.util.TypeUtils;

import java.lang.reflect.Type;

final class ObjectReaderImplClass
        extends ObjectReaderPrimitive {
    static final ObjectReaderImplClass INSTANCE = new ObjectReaderImplClass();
    static final long TYPE_HASH = Fnv.hashCode64("java.lang.Class");

    ObjectReaderImplClass() {
        super(Class.class);
    }

    @Override
    public Object readJSONBObject(JSONReader jsonReader, Type fieldType, Object fieldName, long features) {
        if (jsonReader.nextIfMatch(JSONB.Constants.BC_TYPED_ANY)) {
            long valueHashCode = jsonReader.readTypeHashCode();
            if (valueHashCode != TYPE_HASH) {
                throw new JSONException(jsonReader.info("not support autoType : " + jsonReader.getString()));
            }
        }
        return readObject(jsonReader, fieldType, fieldName, features);
    }

    @Override
    public Object readObject(JSONReader jsonReader, Type fieldType, Object fieldName, long features) {
        long classNameHash = jsonReader.readValueHashCode();

        JSONReader.Context context = jsonReader.getContext();
        JSONReader.AutoTypeBeforeHandler typeFilter = context.getContextAutoTypeBeforeHandler();
        if (typeFilter != null) {
            Class<?> filterClass = typeFilter.apply(classNameHash, Class.class, features);
            if (filterClass == null) {
                String className = jsonReader.getString();
                filterClass = typeFilter.apply(className, Class.class, features);
            }

            if (filterClass != null) {
                return filterClass;
            }
        }

        String className = jsonReader.getString();

        // Defence-in-depth: refuse to load any class whose name matches the FQCN deny table before
        // invoking TypeUtils.loadClass. Without this check, an attacker controlling JSON input
        // could send {"@type":"java.lang.Class","val":"com.sun.org.apache.xalan.internal.xsltc.trax.TemplatesImpl"}
        // and rely on the outer checkAutoType to silently permit the resolution because the inner
        // Class.forName runs in a privileged context. This makes the policy explicit and matches
        // the same safety check applied to the fastjson 1.x MiscCodec branch.
        for (int i = 0; i < JDKUtils.AUTO_TYPE_DENY_FQCN.length; i++) {
            if (className.equals(JDKUtils.AUTO_TYPE_DENY_FQCN[i])) {
                throw new JSONException(jsonReader.info("autoType is not support : " + className));
            }
        }

        boolean classForName = ((context.getFeatures() | features) & JSONReader.Feature.SupportClassForName.mask) != 0;
        if (!classForName) {
            String msg = jsonReader.info("not support ClassForName : " + className + ", you can config 'JSONReader.Feature.SupportClassForName'");
            throw new JSONException(msg);
        }

        Class mappingClass = TypeUtils.getMapping(className);
        if (mappingClass != null) {
            return mappingClass;
        }

        ObjectReaderProvider provider = context.getProvider();
        Class<?> resolvedClass = provider.checkAutoType(className, null, JSONReader.Feature.SupportAutoType.mask);
        if (resolvedClass == null) {
            throw new JSONException(jsonReader.info("class not found " + className));
        }
        // Defence-in-depth: even after the outer checkAutoType gate has run, re-check the resolved
        // class against the FQCN deny table. This closes the residual surface where
        // SupportClassForName is opted in and the outer checkAutoType would otherwise have to
        // assume the resolved class is safe.
        if (JDKUtils.isAutoTypeDenyClass(resolvedClass)) {
            throw new JSONException(jsonReader.info("autoType is not support : " + className));
        }
        return resolvedClass;
    }

    /**
     * Resolves a class name read for a Method or Field value, applying the same checks as a Class value.
     */
    static Class<?> loadClass(JSONReader.Context context, String className, long features) {
        JSONReader.AutoTypeBeforeHandler typeFilter = context.getContextAutoTypeBeforeHandler();
        if (typeFilter != null && className != null) {
            Class<?> filterClass = typeFilter.apply(className, null, features);
            if (filterClass != null) {
                return filterClass;
            }
        }

        Class<?> resolvedClass = className == null ? null : TypeUtils.getMapping(className);
        if (resolvedClass == null) {
            resolvedClass = context.getProvider().checkAutoType(className, null, JSONReader.Feature.SupportAutoType.mask);
        }
        if (resolvedClass == null) {
            throw new JSONException("class not found " + className);
        }
        return resolvedClass;
    }
}

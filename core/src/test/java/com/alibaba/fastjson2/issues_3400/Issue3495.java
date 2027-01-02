package com.alibaba.fastjson2.issues_3400;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONB;
import com.alibaba.fastjson2.JSONReader;
import com.alibaba.fastjson2.TypeReference;
import com.alibaba.fastjson2.annotation.JSONCreator;
import com.alibaba.fastjson2.reader.ObjectReaderCreator;
import com.alibaba.fastjson2.reader.ObjectReaderProvider;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Type;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Tag("regression")
public class Issue3495 {
    @Test
    public void nestedConstructorParameter() {
        Type type = TypeReference.parametricType(Response.class, Result.class);
        JSONReader.Context context = new JSONReader.Context(new ObjectReaderProvider(ObjectReaderCreator.INSTANCE));
        String json = "{\"data\":{\"outputs\":{\"msg\":\"ok\"}}}";
        Response<?> response = JSON.parseObject(json, type, context);

        assertEquals("ok", assertInstanceOf(Result.class, response.data.outputs).msg);
        assertNull(JSON.<Response<?>>parseObject("{\"data\":null}", type, context).data);
    }

    @Test
    public void nestedConstructorParameterJSONB() {
        Type type = TypeReference.parametricType(Response.class, Result.class);
        JSONReader.Context context = new JSONReader.Context(new ObjectReaderProvider(ObjectReaderCreator.INSTANCE));
        byte[] bytes = JSONB.toBytes(JSON.parseObject("{\"data\":{\"outputs\":{\"msg\":\"ok\"}}}"));
        try (JSONReader reader = JSONReader.ofJSONB(bytes, context)) {
            Response<?> response = reader.read(type);
            assertEquals("ok", assertInstanceOf(Result.class, response.data.outputs).msg);
        }
    }

    @Test
    public void rawMapStillConvertsListElements() {
        Batch batch = ObjectReaderCreator.INSTANCE.createObjectReader(Batch.class)
                .createInstance(Collections.singletonMap("items",
                        Collections.singletonList(Collections.singletonMap("msg", "ok"))), 0);
        assertEquals("ok", batch.items.get(0).msg);
    }

    public static class Batch {
        public final List<Result> items;

        @JSONCreator
        public Batch(List<Result> items) {
            this.items = items;
        }
    }

    public static class Response<T> {
        public final Data<T> data;

        @JSONCreator
        public Response(Data<T> data) {
            this.data = data;
        }
    }

    public static class Data<T> {
        public final T outputs;

        public Data(T outputs) {
            this.outputs = outputs;
        }
    }

    public static class Result {
        public String msg;
    }
}

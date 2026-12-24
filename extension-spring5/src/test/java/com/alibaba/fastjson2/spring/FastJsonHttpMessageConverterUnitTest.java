package com.alibaba.fastjson2.spring;

import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.support.config.FastJsonConfig;
import com.alibaba.fastjson2.support.spring.http.converter.FastJsonHttpMessageConverter;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpOutputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.*;

public class FastJsonHttpMessageConverterUnitTest {
    @Test
    public void readDecodedBodyWithCompressedContentLength() throws Exception {
        String value = String.join("", Collections.nCopies(128, "order"));
        byte[] json = ("{\"value\":\"" + value + "\"}").getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream compressed = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(compressed)) {
            gzip.write(json);
        }
        assertTrue(compressed.size() < json.length);

        try (InputStream decoded = new GZIPInputStream(new ByteArrayInputStream(compressed.toByteArray()))) {
            MockHttpInputMessage message = new MockHttpInputMessage(decoded);
            message.getHeaders().set(HttpHeaders.CONTENT_ENCODING, "gzip");
            message.getHeaders().setContentLength(compressed.size());
            JSONObject body = (JSONObject) new FastJsonHttpMessageConverter().read(JSONObject.class, message);
            assertEquals(value, body.getString("value"));
        }
    }

    @Test
    public void test() throws Exception {
        FastJsonHttpMessageConverter messageConverter = new FastJsonHttpMessageConverter();
        messageConverter.setFastJsonConfig(new FastJsonConfig());
        assertNotNull(messageConverter.getFastJsonConfig());
        assertTrue(messageConverter.canRead(VO.class, VO.class, MediaType.APPLICATION_JSON));
        assertTrue(messageConverter.canWrite(VO.class, VO.class, MediaType.APPLICATION_JSON));

        // 验证defaultCharset是否正确设置为UTF-8
        assertEquals(StandardCharsets.UTF_8, messageConverter.getDefaultCharset());

        messageConverter.setSupportedMediaTypes(Arrays
                .asList(new MediaType[]{MediaType.APPLICATION_JSON}));
        assertEquals(1, messageConverter.getSupportedMediaTypes().size());

        Method method = FastJsonHttpMessageConverter.class.getDeclaredMethod(
                "supports", Class.class);
        method.setAccessible(true);
        method.invoke(messageConverter, int.class);

        VO vo = (VO) messageConverter.read(VO.class, VO.class, new HttpInputMessage() {
            @Override
            public InputStream getBody() {
                return new ByteArrayInputStream("{\"id\":123}".getBytes(Charset.forName("UTF-8")));
            }

            @Override
            public HttpHeaders getHeaders() {
                return new HttpHeaders();
            }
        });
        assertEquals(vo.getId(), 123);

        messageConverter.write(vo, VO.class, MediaType.APPLICATION_JSON, new HttpOutputMessage() {
            @Override
            public OutputStream getBody() {
                return new ByteArrayOutputStream();
            }

            @Override
            public HttpHeaders getHeaders() {
                return new HttpHeaders();
            }
        });
    }

    @Test
    public void testContentLengthHeader() throws Exception {
        FastJsonHttpMessageConverter messageConverter = new FastJsonHttpMessageConverter();
        messageConverter.setFastJsonConfig(new FastJsonConfig());
        assertNotNull(messageConverter.getFastJsonConfig());
        assertTrue(messageConverter.canRead(VO.class, VO.class, MediaType.APPLICATION_JSON));
        assertTrue(messageConverter.canWrite(VO.class, VO.class, MediaType.APPLICATION_JSON));

        messageConverter.setSupportedMediaTypes(Arrays
                .asList(new MediaType[] {MediaType.APPLICATION_JSON}));
        assertEquals(1, messageConverter.getSupportedMediaTypes().size());

        Method method = FastJsonHttpMessageConverter.class.getDeclaredMethod(
                "supports", Class.class);
        method.setAccessible(true);
        method.invoke(messageConverter, int.class);

        VO vo = (VO) messageConverter.read(VO.class, VO.class, new HttpInputMessage() {
            @Override
            public InputStream getBody() {
                return new ByteArrayInputStream("{\"id\":123}".getBytes(Charset.forName("UTF-8")));
            }

            @Override
            public HttpHeaders getHeaders() {
                return new HttpHeaders();
            }
        });
        assertEquals(vo.getId(), 123);

        final MockHttpServletResponse mockHttpServletResponse = new MockHttpServletResponse();
        messageConverter.write(vo, VO.class, MediaType.APPLICATION_JSON, new ServletServerHttpResponse(mockHttpServletResponse));
        final String contentLength = mockHttpServletResponse.getHeader(HttpHeaders.CONTENT_LENGTH);
        assertEquals("10", contentLength);
    }

    public static class VO {
        private int id;

        public int getId() {
            return id;
        }

        public void setId(int id) {
            this.id = id;
        }
    }
}

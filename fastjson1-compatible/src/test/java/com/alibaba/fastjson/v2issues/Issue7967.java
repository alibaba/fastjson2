package com.alibaba.fastjson.v2issues;

import com.alibaba.fastjson.JSON;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

public class Issue7967 {
    public static class ClusterMessage {
        public IntelligenceMessage message;
    }

    public static class IntelligenceMessage {
        public byte[] payload;
        public ChannelMessage payloadObject;
    }

    public static class ChannelMessage {
        public PayloadMessage bizContent;
    }

    public static class PayloadMessage {
        public String bizContent;
    }

    @Test
    public void testParseBase64FollowedByEscapedJson() {
        String expectedPayload = "{\"bizContent\":{\"bizContent\":\"{\\\"action\\\":\\\"testAction\\\",\\\"order_id\\\":123123123123}\"}}";
        String expectedBizContent = "{\"action\":\"testAction\",\"order_id\":123123123123}";
        String json = "{\"message\":{"
                + "\"payload\":\"eyJiaXpDb250ZW50Ijp7ImJpekNvbnRlbnQiOiJ7XCJhY3Rpb25cIjpcInRlc3RBY3Rpb25cIixcIm9yZGVyX2lkXCI6MTIzMTIzMTIzMTIzfSJ9fQ==\","
                + "\"payloadObject\":{\"bizContent\":{\"bizContent\":\"{\\\"action\\\":\\\"testAction\\\",\\\"order_id\\\":123123123123}\"}}"
                + "}}";

        ClusterMessage fromBytes = JSON.parseObject(json.getBytes(StandardCharsets.UTF_8), ClusterMessage.class);
        assertNotNull(fromBytes);
        assertEquals(expectedPayload, new String(fromBytes.message.payload, StandardCharsets.UTF_8));
        assertEquals(expectedBizContent, fromBytes.message.payloadObject.bizContent.bizContent);

        ClusterMessage fromString = JSON.parseObject(json, ClusterMessage.class);
        assertNotNull(fromString);
        assertEquals(expectedPayload, new String(fromString.message.payload, StandardCharsets.UTF_8));
        assertEquals(expectedBizContent, fromString.message.payloadObject.bizContent.bizContent);
    }
}

package com.alibaba.fastjson2.issues_7000;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONWriter;
import com.alibaba.fastjson2.annotation.JSONField;
import com.alibaba.fastjson2.annotation.JSONType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("regression")
public class Issue7638 {
    public static class PropsValue {
        public String commonField;
    }

    public static class TextPropsValue extends PropsValue {
        public String attrText;
    }

    public static class ButtonPropsValue extends PropsValue {
        public String attrButton;
    }

    public static class Element {
        public PropsValue propsValue;
    }

    public static class RefDetectElement {
        public PropsValue propsValue;
    }

    public static class BeanToArrayElement {
        public PropsValue propsValue;
    }

    public static class UnwrappedElement {
        @JSONField(unwrapped = true)
        public PropsValue propsValue;
    }

    @JSONType(alphabetic = false)
    public static class OrderedPropsValue extends PropsValue {
        public String zebra;
        public String apple;
    }

    public static class OrderedUnwrappedElement {
        @JSONField(unwrapped = true)
        public PropsValue propsValue;
    }

    public static class SortedUnwrappedElement {
        @JSONField(unwrapped = true, serializeFeatures = JSONWriter.Feature.SortFieldNamesAlphabetically)
        public PropsValue propsValue;
    }

    public static class FieldBasedElement {
        @JSONField(serializeFeatures = JSONWriter.Feature.FieldBased)
        public PropsValue propsValue;
    }

    public static class Message {
        public Object payload;
    }

    public static class ListMessage {
        public Object payload;
    }

    private static TextPropsValue text() {
        TextPropsValue value = new TextPropsValue();
        value.commonField = "common";
        value.attrText = "hello";
        return value;
    }

    private static ButtonPropsValue button() {
        ButtonPropsValue value = new ButtonPropsValue();
        value.commonField = "common";
        value.attrButton = "click";
        return value;
    }

    private static OrderedPropsValue ordered() {
        OrderedPropsValue value = new OrderedPropsValue();
        value.commonField = "common";
        value.zebra = "z";
        value.apple = "a";
        return value;
    }

    @Test
    public void testPolymorphicFieldAfterWritePriming() {
        Element element1 = new Element();
        element1.propsValue = text();
        JSON.toJSONString(element1);

        Element element2 = new Element();
        element2.propsValue = button();
        String expected = JSON.toJSONString(element2);
        assertTrue(expected.contains("\"attrButton\":\"click\""), expected);
        assertEquals(expected, JSON.toJSON(element2).toString());
    }

    @Test
    public void testPolymorphicFieldAfterReferenceDetectionPriming() {
        RefDetectElement element1 = new RefDetectElement();
        element1.propsValue = text();
        JSON.toJSON(element1, JSONWriter.Feature.ReferenceDetection);

        RefDetectElement element2 = new RefDetectElement();
        element2.propsValue = button();
        assertEquals(JSON.toJSONString(element2), JSON.toJSON(element2).toString());
    }

    @Test
    public void testBeanToArrayAfterPriming() {
        BeanToArrayElement element1 = new BeanToArrayElement();
        element1.propsValue = text();
        JSON.toJSONString(element1);

        // the variant feature must not fall back to the declared-type writer, which would
        // silently drop the subclass-only field even though the runtime class matches the memo
        JSONObject json = (JSONObject) JSON.toJSON(element1, JSONWriter.Feature.BeanToArray);
        JSONObject propsValue = json.getJSONObject("propsValue");
        assertNotNull(propsValue);
        assertEquals("hello", propsValue.getString("attrText"));
        assertEquals("common", propsValue.getString("commonField"));
    }

    @Test
    public void testFieldBasedFieldAfterPriming() {
        FieldBasedElement element1 = new FieldBasedElement();
        element1.propsValue = text();
        JSON.toJSONString(element1);

        JSONObject json = (JSONObject) JSON.toJSON(element1);
        JSONObject propsValue = json.getJSONObject("propsValue");
        assertNotNull(propsValue);
        assertEquals("hello", propsValue.getString("attrText"));
        assertEquals("common", propsValue.getString("commonField"));
    }

    @Test
    public void testUnwrappedPolymorphicField() {
        // unprimed: resolve by the runtime class so the subclass-only field is not dropped
        UnwrappedElement unprimed = new UnwrappedElement();
        unprimed.propsValue = button();
        JSONObject json = (JSONObject) JSON.toJSON(unprimed);
        assertEquals("click", json.getString("attrButton"));
        assertEquals("common", json.getString("commonField"));

        UnwrappedElement element1 = new UnwrappedElement();
        element1.propsValue = text();
        JSON.toJSONString(element1);

        // primed with TextPropsValue: converting a ButtonPropsValue must neither throw
        // "attrText get error" nor drop the subclass-only field
        UnwrappedElement element2 = new UnwrappedElement();
        element2.propsValue = button();
        json = (JSONObject) JSON.toJSON(element2);
        assertEquals("click", json.getString("attrButton"));
        assertEquals("common", json.getString("commonField"));
        assertFalse(json.containsKey("attrText"));

        // a null unwrapped value contributes no entries
        UnwrappedElement nullElement = new UnwrappedElement();
        assertEquals("{}", JSON.toJSON(nullElement).toString());
    }

    @Test
    public void testUnwrappedSortedVariants() {
        // alphabetic = false keeps the declaration order, so switching to the sorted variant
        // is observable in the output
        OrderedUnwrappedElement natural = new OrderedUnwrappedElement();
        natural.propsValue = ordered();
        String naturalJson = JSON.toJSONString(natural);
        assertTrue(naturalJson.indexOf("zebra") < naturalJson.indexOf("apple"), naturalJson);

        // priming with the natural writer must not leak into the sorted conversion
        JSONObject sorted = JSONObject.from(natural, JSONWriter.Feature.SortFieldNamesAlphabetically);
        assertEquals(JSON.toJSONString(natural, JSONWriter.Feature.SortFieldNamesAlphabetically), sorted.toString());
        assertTrue(sorted.toString().indexOf("apple") < sorted.toString().indexOf("zebra"), sorted.toString());

        // field-level sorted features must be merged into the resolution even though the
        // enclosing writer is the natural one
        SortedUnwrappedElement fieldSorted = new SortedUnwrappedElement();
        fieldSorted.propsValue = ordered();
        String expected = JSON.toJSONString(fieldSorted);
        assertTrue(expected.indexOf("apple") < expected.indexOf("zebra"), expected);
        assertEquals(expected, JSONObject.from(fieldSorted).toString());
    }

    @Test
    public void testObjectPayloadIntArrayPrimingOrder() {
        Message unprimed = new Message();
        unprimed.payload = new int[]{3, 4};
        Object payload = ((JSONObject) JSON.toJSON(unprimed)).get("payload");
        assertTrue(payload instanceof JSONArray);

        Message primer = new Message();
        primer.payload = new int[]{1, 2};
        JSON.toJSONString(primer);

        // priming with int[] must not leave the raw array in the tree: the result is the same
        // JSONArray the unprimed path and toJSONString produce
        Message message = new Message();
        message.payload = new int[]{3, 4};
        JSONObject json = (JSONObject) JSON.toJSON(message);
        payload = json.get("payload");
        assertTrue(payload instanceof JSONArray);
        assertEquals("[3,4]", payload.toString());
        assertEquals(JSON.toJSONString(message), json.toString());
    }

    @Test
    public void testObjectPayloadListPrimingOrder() {
        List<TextPropsValue> list = new ArrayList<>();
        list.add(text());

        ListMessage unprimed = new ListMessage();
        unprimed.payload = list;
        Object payload = ((JSONObject) JSON.toJSON(unprimed)).get("payload");
        assertTrue(payload instanceof JSONArray);
        assertTrue(((JSONArray) payload).get(0) instanceof JSONObject);

        ListMessage primer = new ListMessage();
        primer.payload = list;
        JSON.toJSONString(primer);

        ListMessage message = new ListMessage();
        message.payload = list;
        JSONObject json = (JSONObject) JSON.toJSON(message);
        payload = json.get("payload");
        assertTrue(payload instanceof JSONArray);
        assertTrue(((JSONArray) payload).get(0) instanceof JSONObject);
        assertEquals(JSON.toJSONString(message), json.toString());
    }

    public static class GetterPropsValue {
        private String commonField;

        public String getCommonField() {
            return commonField;
        }

        public void setCommonField(String commonField) {
            this.commonField = commonField;
        }
    }

    public static class GetterTextPropsValue extends GetterPropsValue {
        private String attrText;

        public String getAttrText() {
            return attrText;
        }

        public void setAttrText(String attrText) {
            this.attrText = attrText;
        }
    }

    public static class GetterButtonPropsValue extends GetterPropsValue {
        private String attrButton;

        public String getAttrButton() {
            return attrButton;
        }

        public void setAttrButton(String attrButton) {
            this.attrButton = attrButton;
        }
    }

    public static class GetterElement {
        private GetterPropsValue propsValue;

        public GetterPropsValue getPropsValue() {
            return propsValue;
        }

        public void setPropsValue(GetterPropsValue propsValue) {
            this.propsValue = propsValue;
        }
    }

    @Test
    public void testOriginalIssueWithGetters() {
        // the exact shape of the original report: private fields with getter/setter accessors
        GetterTextPropsValue textValue = new GetterTextPropsValue();
        textValue.setCommonField("common");
        textValue.setAttrText("hello");
        GetterElement element1 = new GetterElement();
        element1.setPropsValue(textValue);
        JSON.toJSONString(element1);

        GetterButtonPropsValue buttonValue = new GetterButtonPropsValue();
        buttonValue.setCommonField("common");
        buttonValue.setAttrButton("click");
        GetterElement element2 = new GetterElement();
        element2.setPropsValue(buttonValue);

        assertEquals("{\"propsValue\":{\"attrButton\":\"click\",\"commonField\":\"common\"}}",
                JSON.toJSON(element2).toString());
    }
}

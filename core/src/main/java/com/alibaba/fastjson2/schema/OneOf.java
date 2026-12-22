package com.alibaba.fastjson2.schema;

import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONObject;

final class OneOf
        extends JSONSchema {
    final JSONSchema[] items;

    public OneOf(JSONSchema[] items) {
        super(null, null);
        this.items = items;
    }

    public OneOf(JSONObject input, JSONSchema parent) {
        super(input);
        JSONArray items = input.getJSONArray("oneOf");
        if (items == null || items.isEmpty()) {
            throw new JSONException("oneOf not found");
        }

        this.items = new JSONSchema[items.size()];
        for (int i = 0; i < this.items.length; i++) {
            Object item = items.get(i);
            if (item instanceof Boolean) {
                this.items[i] = (Boolean) item ? Any.INSTANCE : Any.NOT_ANY;
            } else if (item instanceof JSONSchema) {
                this.items[i] = (JSONSchema) item;
            } else {
                this.items[i] = JSONSchema.of((JSONObject) item, parent);
            }
            if (this.items[i] instanceof UnresolvedReference) {
                parent.addResolveTask(
                        new UnresolvedReference.ItemsResolveTask(this.items, i, (UnresolvedReference) this.items[i]));
            }
        }
    }

    @Override
    public Type getType() {
        return Type.OneOf;
    }

    @Override
    public JSONObject toJSONObject() {
        return JSONObject.of("oneOf", this.items);
    }

    @Override
    protected ValidateResult validateInternal(Object value) {
        int count = 0;
        for (JSONSchema item : items) {
            ValidateResult result = item.validate(value);
            if (result.isSuccess()) {
                count++;
                if (count > 1) {
                    return FAIL_ONE_OF;
                }
            }
        }
        return count != 1 ? FAIL_ONE_OF : SUCCESS;
    }
}

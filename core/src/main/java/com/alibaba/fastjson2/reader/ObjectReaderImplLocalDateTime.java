package com.alibaba.fastjson2.reader;

import com.alibaba.fastjson2.JSONReader;
import com.alibaba.fastjson2.codec.DateTimeCodec;
import com.alibaba.fastjson2.util.DateUtils;

import java.lang.reflect.Type;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

class ObjectReaderImplLocalDateTime
        extends DateTimeCodec
        implements ObjectReader {
    static final ObjectReaderImplLocalDateTime INSTANCE = new ObjectReaderImplLocalDateTime(null, null);

    public ObjectReaderImplLocalDateTime(String format, Locale locale) {
        super(format, locale);
    }

    @Override
    public Class getObjectClass() {
        return LocalDateTime.class;
    }

    @Override
    public Object readJSONBObject(JSONReader jsonReader, Type fieldType, Object fieldName, long features) {
        return jsonReader.readLocalDateTime();
    }

    @Override
    public Object readObject(JSONReader jsonReader, Type fieldType, Object fieldName, long features) {
        // 若使用的是JSONReaderJSONB则使用JSONReaderJSONB定义的时间序反列化方法
        if (jsonReader.jsonb) {
            return readJSONBObject(jsonReader, fieldType, fieldName, features);
        }

        JSONReader.Context context = jsonReader.getContext();

        if (jsonReader.isInt()) {
            if (!yyyyMMddhhmmss19 && !formatMillis && !formatISO8601 && !formatUnixTime) {
                DateTimeFormatter formatter = getDateFormatter();
                if (formatter != null) {
                    String str = jsonReader.readString();
                    return LocalDateTime.parse(str, formatter);
                }
            }

            long millis = jsonReader.readInt64Value();

            if (formatUnixTime) {
                millis *= 1000;
            }

            Instant instant = Instant.ofEpochMilli(millis);
            ZoneId zoneId = context.getZoneId();
            return LocalDateTime.ofInstant(instant, zoneId);
        }

        if (jsonReader.readIfNull()) {
            return null;
        }

        if (format == null || yyyyMMdd8 || yyyyMMdd10 || formatISO8601) {
            return jsonReader.readLocalDateTime();
        }

        if (yyyyMMddhhmmss19) {
            return readDateTime19(jsonReader, context);
        }

        String str = jsonReader.readString();
        if (str.isEmpty()) {
            return null;
        }

        if (formatMillis || formatUnixTime) {
            long millis = Long.parseLong(str);
            if (formatUnixTime) {
                millis *= 1000L;
            }
            Instant instant = Instant.ofEpochMilli(millis);
            return LocalDateTime.ofInstant(instant, context.getZoneId());
        }

        DateTimeFormatter formatter = getDateFormatter(context.getLocale());
        if (!formatHasHour) {
            return LocalDateTime.of(
                    LocalDate.parse(str, formatter),
                    LocalTime.MIN
            );
        }
        if (!formatHasDay) {
            return LocalDateTime.of(
                    LocalDate.of(1970, 1, 1),
                    LocalTime.parse(str, formatter)
            );
        }
        return LocalDateTime.parse(str, formatter);
    }

    private static LocalDateTime readDateTime19(JSONReader jsonReader, JSONReader.Context context) {
        if (context.getDateFormat() == null
                || context.isFormatyyyyMMddhhmmss19()
                || context.isFormatyyyyMMddhhmmssT19()) {
            return jsonReader.readLocalDateTime();
        }
        return readDateTime19WithFormat(jsonReader, context);
    }

    private static LocalDateTime readDateTime19WithFormat(JSONReader jsonReader, JSONReader.Context context) {
        DateTimeFormatter formatter = context.isFormatyyyyMMdd8() ? null : context.getDateFormatter();
        if (formatter == null) {
            return jsonReader.readLocalDateTime();
        }

        String str = jsonReader.readString();
        if (str == null || str.isEmpty() || "null".equals(str)) {
            return null;
        }
        if (str.length() == 19 && str.charAt(4) == '-' && str.charAt(10) == ' ') {
            LocalDateTime value = DateUtils.parseLocalDateTime19(str, 0);
            if (value != null) {
                return value;
            }
        }

        return context.isFormatHasHour()
                ? LocalDateTime.parse(str, formatter)
                : LocalDate.parse(str, formatter).atStartOfDay();
    }
}

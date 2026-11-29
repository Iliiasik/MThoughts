package mt.common;

import com.google.gson.TypeAdapter;
import com.google.gson.annotations.JsonAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

@JsonAdapter(LocalizedText.Adapter.class)
public final class LocalizedText {
    public static final String ALL = "";

    private final Map<String, String> values;

    private LocalizedText(Map<String, String> values) {
        this.values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    public static LocalizedText of(String text) {
        return new LocalizedText(Map.of(ALL, text));
    }

    public static LocalizedText of(Map<String, String> values) {
        Map<String, String> kept = new LinkedHashMap<>();
        values.forEach((language, text) -> {
            if (language != null && text != null && !text.isBlank()) kept.put(language, text);
        });
        return new LocalizedText(kept);
    }

    public Map<String, String> values() {
        return values;
    }

    public LocalizedText with(String language, String text) {
        Map<String, String> next = new LinkedHashMap<>(values);
        next.put(language, text);
        return of(next);
    }

    public String get(String language) {
        String text = values.get(language);
        if (text == null) text = values.get(SupportedLanguages.DEFAULT);
        if (text == null) text = values.get(ALL);
        if (text == null) text = values.values().stream().findFirst().orElse("");
        return text;
    }

    public boolean isBlank() {
        return values.values().stream().allMatch(String::isBlank);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof LocalizedText text && values.equals(text.values);
    }

    @Override
    public int hashCode() {
        return values.hashCode();
    }

    @Override
    public String toString() {
        return values.toString();
    }

    static final class Adapter extends TypeAdapter<LocalizedText> {
        @Override
        public void write(JsonWriter out, LocalizedText text) throws IOException {
            if (text == null) {
                out.nullValue();
            } else if (text.values.size() == 1 && text.values.containsKey(ALL)) {
                out.value(text.values.get(ALL));
            } else {
                out.beginObject();
                for (Map.Entry<String, String> entry : text.values.entrySet()) {
                    out.name(entry.getKey()).value(entry.getValue());
                }
                out.endObject();
            }
        }

        @Override
        public LocalizedText read(JsonReader in) throws IOException {
            JsonToken token = in.peek();
            if (token == JsonToken.NULL) {
                in.nextNull();
                return null;
            }
            if (token != JsonToken.BEGIN_OBJECT) return of(in.nextString());
            Map<String, String> values = new LinkedHashMap<>();
            in.beginObject();
            while (in.hasNext()) {
                String language = in.nextName();
                if (in.peek() == JsonToken.NULL) {
                    in.nextNull();
                } else {
                    values.put(language, in.nextString());
                }
            }
            in.endObject();
            return of(values);
        }
    }
}

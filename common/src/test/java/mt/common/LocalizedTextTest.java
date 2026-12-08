package mt.common;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalizedTextTest {

    private static final Gson GSON = new Gson();

    @Test
    void plainTextIsTheSameInEveryLanguage() {
        LocalizedText text = LocalizedText.of("Night owl");
        assertEquals("Night owl", text.get("de_de"));
        assertEquals("\"Night owl\"", GSON.toJson(text));
    }

    @Test
    void missingLanguageFallsBackToEnglishThenToAnything() {
        LocalizedText both = LocalizedText.of(Map.of("en_us", "Night owl", "de_de", "Nachteule"));
        assertEquals("Nachteule", both.get("de_de"));
        assertEquals("Night owl", both.get("fr_fr"));
        assertEquals("Nachteule", LocalizedText.of(Map.of("de_de", "Nachteule")).get("fr_fr"));
        assertEquals("", LocalizedText.of(Map.of()).get("fr_fr"));
    }

    @Test
    void blankAndMissingEntriesAreDropped() {
        Map<String, String> values = new HashMap<>();
        values.put("en_us", " ");
        values.put("de_de", null);
        values.put(null, "orphan");
        LocalizedText text = LocalizedText.of(values);
        assertTrue(text.values().isEmpty());
        assertTrue(text.isBlank());
        assertFalse(LocalizedText.of("x").isBlank());
    }

    @Test
    void withMakesANewTextAndKeepsTheOld() {
        LocalizedText english = LocalizedText.of(Map.of("en_us", "Night owl"));
        LocalizedText both = english.with("de_de", "Nachteule");

        assertEquals(1, english.values().size());
        assertEquals("Nachteule", both.get("de_de"));
        assertFalse(both.with("de_de", " ").values().containsKey("de_de"), "a blank translation removes the language");
    }

    @Test
    void equalTextsAreInterchangeable() {
        LocalizedText a = LocalizedText.of(Map.of("en_us", "Night owl"));
        LocalizedText b = LocalizedText.of("x").with("en_us", "Night owl");
        assertNotEquals(a, b);
        assertEquals(a, LocalizedText.of(Map.of("en_us", "Night owl")));
        assertEquals(a.hashCode(), LocalizedText.of(Map.of("en_us", "Night owl")).hashCode());
        assertTrue(a.toString().contains("Night owl"));
    }

    @Test
    void perLanguageTextSurvivesJson() {
        LocalizedText text = LocalizedText.of(Map.of("en_us", "Night owl", "de_de", "Nachteule"));
        assertEquals(text, GSON.fromJson(GSON.toJson(text), LocalizedText.class));
        LocalizedText german = LocalizedText.of(Map.of("de_de", "Nachteule"));
        assertEquals(german, GSON.fromJson(GSON.toJson(german), LocalizedText.class), "one language must stay that language");
        assertEquals(LocalizedText.of(Map.of("de_de", "Nachteule")),
                GSON.fromJson("{\"en_us\":null,\"de_de\":\"Nachteule\"}", LocalizedText.class));
    }
}

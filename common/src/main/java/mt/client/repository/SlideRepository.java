package mt.client.repository;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import mt.MTConstants;
import mt.client.model.Slide;
import mt.client.model.SlideCategory;
import mt.client.model.SlideCollection;
import mt.common.SupportedLanguages;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class SlideRepository {
    private static final Logger LOGGER = LoggerFactory.getLogger("MidnightThoughts");
    private static final Gson GSON = new GsonBuilder().create();

    private static final float SHORT_PERCENTILE = 0.1f;
    private static final float LONG_PERCENTILE = 0.9f;

    private final Map<String, Map<SlideCategory, List<Slide>>> slideCache = new HashMap<>();
    private final Map<String, LengthRange> lengths = new HashMap<>();

    public void loadAllSlides(ResourceManager manager) {
        List<String> languages = SupportedLanguages.codes();
        int total = 0;
        for (String language : languages) {
            int loaded = loadSlidesForLanguage(manager, language);
            if (loaded == 0) {
                LOGGER.warn("No slides were loaded for language: {}", language);
            }
            total += loaded;
        }
        LOGGER.info("Loaded {} slides for {} languages", total, languages.size());
    }

    private int loadSlidesForLanguage(ResourceManager manager, String language) {
        Map<SlideCategory, List<Slide>> categoryMap = new EnumMap<>(SlideCategory.class);

        for (SlideCategory category : SlideCategory.values()) {
            categoryMap.put(category, loadCategory(manager, language, category));
        }

        slideCache.put(language, categoryMap);

        return categoryMap.values().stream().mapToInt(List::size).sum();
    }

    private List<Slide> loadCategory(ResourceManager manager, String language, SlideCategory category) {
        List<Slide> slides = new ArrayList<>();
        ResourceLocation resourceId = MTConstants.id("dreams/" + language + "/" + category.fileName() + ".json");

        try {
            Optional<Resource> resourceOpt = manager.getResource(resourceId);
            if (resourceOpt.isEmpty()) {
                return slides;
            }
            try (InputStreamReader reader = new InputStreamReader(resourceOpt.get().open(), StandardCharsets.UTF_8)) {
                SlideCollection collection = GSON.fromJson(reader, SlideCollection.class);
                if (collection != null && collection.entries() != null) {
                    for (SlideCollection.SlideEntry entry : collection.entries()) {
                        if (entry == null || entry.text() == null || entry.text().isBlank()) continue;
                        float rarity = entry.rarity() > 0f ? entry.rarity() : 1.0f;
                        slides.add(Slide.ofRare(entry.text(), category, rarity));
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load slides from {}: {}", resourceId, e.getMessage());
        }
        return slides;
    }

    public List<Slide> getSlidesByCategory(String language, SlideCategory category) {
        ensureLoaded();
        List<Slide> slides = slidesFrom(slideCache.get(language), category);
        if (!slides.isEmpty()) {
            return slides;
        }
        if (!SupportedLanguages.DEFAULT.equals(language)) {
            return slidesFrom(slideCache.get(SupportedLanguages.DEFAULT), category);
        }
        return List.of();
    }

    private List<Slide> slidesFrom(Map<SlideCategory, List<Slide>> categoryMap, SlideCategory category) {
        if (categoryMap == null) {
            return List.of();
        }
        List<Slide> slides = categoryMap.get(category);
        return slides != null ? slides : List.of();
    }

    public LengthRange lengthRange(String language) {
        return lengths.computeIfAbsent(language, this::measure);
    }

    private LengthRange measure(String language) {
        List<Integer> sizes = new ArrayList<>();
        for (SlideCategory category : SlideCategory.values()) {
            for (Slide slide : getSlidesByCategory(language, category)) sizes.add(slide.plainLength());
        }
        if (sizes.isEmpty()) return new LengthRange(0, 0);
        Collections.sort(sizes);
        int last = sizes.size() - 1;
        return new LengthRange(sizes.get(Math.round(last * SHORT_PERCENTILE)), sizes.get(Math.round(last * LONG_PERCENTILE)));
    }

    public record LengthRange(int shortest, int longest) {
        public float position(int length) {
            if (longest <= shortest) return 0.5f;
            return Math.max(0.0f, Math.min(1.0f, (length - shortest) / (float) (longest - shortest)));
        }
    }

    private void ensureLoaded() {
        if (!slideCache.isEmpty()) return;
        LOGGER.warn("Slides were requested before the resource reload finished, loading them now");
        loadAllSlides(Minecraft.getInstance().getResourceManager());
    }

    public void clearCache() {
        slideCache.clear();
        lengths.clear();
    }
}

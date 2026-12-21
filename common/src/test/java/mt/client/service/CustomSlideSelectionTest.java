package mt.client.service;

import mt.cache.ServerConfigCache;
import mt.client.model.Slide;
import mt.client.model.SlideCategory;
import mt.client.repository.SlideRepository;
import mt.common.SupportedLanguages;
import mt.common.UserSlide;
import mt.config.MidnightThoughtsConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CustomSlideSelectionTest {

    private static PathPackResources pack(Path root) {
        return new PathPackResources(new PackLocationInfo("midnightthoughts", Component.literal("midnightthoughts"), PackSource.BUILT_IN, Optional.empty()), root);
    }

    private static final Map<SlideCategory, String> FILES = Map.of(
            SlideCategory.FACT, "facts",
            SlideCategory.LORE, "lore",
            SlideCategory.SURREAL, "surreal",
            SlideCategory.SPECIAL, "special",
            SlideCategory.NIGHTMARE, "nightmares");

    private static final int DRAWS = 200;

    @TempDir
    Path gameDir;

    private String previousUserDir;

    @BeforeEach
    void redirectGameDirectory() {
        previousUserDir = System.getProperty("user.dir");
        System.setProperty("user.dir", gameDir.toString());
        ServerConfigCache.clear();
        MidnightThoughtsConfig.reload();
    }

    @AfterEach
    void restoreGameDirectory() {
        System.setProperty("user.dir", previousUserDir);
        MidnightThoughtsConfig.reload();
    }

    static SlideRepository builtInSlides() {
        String project = System.getProperty("midnightthoughts.projectDir", "");
        Path resources = Paths.get(project).resolve(Paths.get("src", "main", "resources"));
        SlideRepository repository = new SlideRepository();
        try (MultiPackResourceManager manager = new MultiPackResourceManager(PackType.CLIENT_RESOURCES,
                List.of(pack(resources)))) {
            repository.loadAllSlides(manager);
        }
        return repository;
    }

    private static String custom(String language, String file) {
        return "custom " + language + " " + file;
    }

    private static SlideService serviceWith(Map<String, List<String>> content) {
        UserContentLoader loader = new UserContentLoader();
        Map<String, List<UserSlide>> slides = new HashMap<>();
        content.forEach((key, texts) -> slides.put(key, texts.stream().map(UserSlide::of).toList()));
        loader.applyServerContent(slides);
        return new SlideService(builtInSlides(), loader, MidnightThoughtsConfig.getInstance());
    }

    private static Map<String, List<String>> everything() {
        Map<String, List<String>> content = new HashMap<>();
        for (String language : SupportedLanguages.codes()) {
            for (String file : FILES.values()) {
                content.put(language + ":" + file, List.of(custom(language, file)));
            }
        }
        return content;
    }

    private static void replaceBuiltInSlides(boolean replace) {
        MidnightThoughtsConfig.getInstance().getSleepOverlay().userContentReplaces = replace;
    }

    @Test
    void replaceModeShowsOnlyCustomSlidesInEveryLanguage() {
        replaceBuiltInSlides(true);
        SlideService service = serviceWith(everything());

        for (String language : SupportedLanguages.codes()) {
            for (int i = 0; i < 20; i++) {
                for (Map.Entry<SlideCategory, String> category : FILES.entrySet()) {
                    Slide slide = service.next(language, category.getKey());
                    assertNotNull(slide, category.getValue() + " in " + language);
                    assertEquals(custom(language, category.getValue()), slide.text(), category.getValue() + " in " + language);
                    assertEquals(category.getKey(), slide.category(), "category of the custom slide");
                }
            }
        }
    }

    @Test
    void mixModeShowsCustomAndBuiltInSlides() {
        replaceBuiltInSlides(false);
        SlideService service = serviceWith(everything());

        for (Map.Entry<SlideCategory, String> category : FILES.entrySet()) {
            int custom = 0;
            int builtIn = 0;
            for (int i = 0; i < DRAWS; i++) {
                Slide slide = service.next("en_us", category.getKey());
                if (custom("en_us", category.getValue()).equals(slide.text())) custom++;
                else builtIn++;
            }
            assertTrue(custom > 0 && builtIn > 0,
                    category.getValue() + " did not mix: " + custom + " custom, " + builtIn + " built-in");
        }
    }

    @Test
    void onlyTheCategoriesWithCustomFilesAreReplaced() {
        replaceBuiltInSlides(true);
        SlideService service = serviceWith(Map.of("en_us:lore", List.of(custom("en_us", "lore"))));

        for (int i = 0; i < 20; i++) {
            assertEquals(custom("en_us", "lore"), service.next("en_us", SlideCategory.LORE).text(), "lore");
            assertNotNull(service.next("en_us", SlideCategory.NIGHTMARE), "nightmares without a custom file");
            assertNotNull(service.next("en_us", SlideCategory.SURREAL), "surreal without a custom file");
        }
    }

    @Test
    void customSlidesOfOneLanguageNeverShowInAnother() {
        replaceBuiltInSlides(true);
        SlideService service = serviceWith(Map.of("ru_ru:nightmares", List.of(custom("ru_ru", "nightmares"))));

        assertEquals(custom("ru_ru", "nightmares"), service.next("ru_ru", SlideCategory.NIGHTMARE).text(), "russian nightmares");
        for (String language : SupportedLanguages.codes()) {
            if (language.equals("ru_ru")) continue;
            for (int i = 0; i < 10; i++) {
                assertNotEquals(custom("ru_ru", "nightmares"), service.next(language, SlideCategory.NIGHTMARE).text(),
                        "nightmares leaked into " + language);
            }
        }
    }

    @Test
    void builtInSlidesDoNotRepeatWithinTheMemory() {
        replaceBuiltInSlides(false);
        SlideService service = serviceWith(Map.of());
        SlideRepository repository = builtInSlides();

        for (SlideCategory category : FILES.keySet()) {
            int pool = repository.getSlidesByCategory("en_us", category).size();
            int memory = SlideHistory.memory(category, pool);
            List<String> recent = new java.util.ArrayList<>();
            for (int i = 0; i < pool * 3; i++) {
                String text = service.next("en_us", category).text();
                assertFalse(recent.contains(text), category + " repeated within " + memory + " slides: " + text);
                recent.add(text);
                if (recent.size() > memory) recent.removeFirst();
            }
        }
    }
}

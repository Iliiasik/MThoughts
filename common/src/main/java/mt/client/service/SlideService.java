package mt.client.service;

import mt.client.model.Slide;
import mt.client.model.SlideCategory;
import mt.client.repository.SlideRepository;
import mt.common.SupportedLanguages;
import mt.common.UserSlide;
import mt.config.MidnightThoughtsConfig;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class SlideService {
    private final SlideRepository slideRepository;
    private final UserContentLoader userContent;
    private final MidnightThoughtsConfig config;
    private final SlideHistory history = new SlideHistory();

    public SlideService(SlideRepository slideRepository, UserContentLoader userContent, MidnightThoughtsConfig config) {
        this.slideRepository = slideRepository;
        this.userContent = userContent;
        this.config = config;
    }

    public void prepare() {
        slideRepository.ensureLoaded();
    }

    public void release() {
        slideRepository.clearCache();
    }

    public Slide next(String language, SlideCategory category) {
        List<Slide> builtIn = slideRepository.getSlidesByCategory(language, category);
        List<Slide> custom = custom(language, category);
        if (custom.isEmpty()) return history.pick(category, builtIn, List.of());
        if (config.isUserContentReplaces()) return history.pick(category, custom, List.of());
        return ThreadLocalRandom.current().nextBoolean()
                ? history.pick(category, custom, builtIn)
                : history.pick(category, builtIn, custom);
    }

    public Slide next() {
        String language = currentLanguage();
        if (ThreadLocalRandom.current().nextFloat() < config.getSpecialSlideChance()) {
            Slide special = next(language, SlideCategory.SPECIAL);
            if (special != null) return special;
        }
        Slide slide = next(language, randomCategory());
        return slide != null ? slide : next(language, SlideCategory.FACT);
    }

    public float relativeLength(Slide slide) {
        if (slide == null) return 0.5f;
        return slideRepository.lengthRange(currentLanguage()).position(slide.plainLength());
    }

    private List<Slide> custom(String language, SlideCategory category) {
        List<UserSlide> entries = userContent.loadEntries(language, category.fileName());
        List<Slide> slides = new ArrayList<>(entries.size());
        for (UserSlide entry : entries) slides.add(Slide.ofRare(entry.text(), category, entry.rarity()));
        return slides;
    }

    private static SlideCategory randomCategory() {
        float random = ThreadLocalRandom.current().nextFloat();
        if (random < 0.4f) return SlideCategory.FACT;
        if (random < 0.7f) return SlideCategory.LORE;
        return SlideCategory.SURREAL;
    }

    public String currentLanguage() {
        return SupportedLanguages.fromLocale(Minecraft.getInstance().getLanguageManager().getSelected());
    }
}

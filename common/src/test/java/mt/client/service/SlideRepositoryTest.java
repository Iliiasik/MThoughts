package mt.client.service;

import mt.client.model.Slide;
import mt.client.model.SlideCategory;
import mt.client.repository.SlideRepository;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SlideRepositoryTest {

    private static PathPackResources pack(Path root) {
        return new PathPackResources(new PackLocationInfo("test", Component.literal("test"), PackSource.BUILT_IN, Optional.empty()), root);
    }

    @TempDir
    Path pack;

    private void write(String language, String file, String json) throws IOException {
        Path path = pack.resolve("assets/midnightthoughts/dreams/" + language + "/" + file + ".json");
        Files.createDirectories(path.getParent());
        Files.writeString(path, json, StandardCharsets.UTF_8);
    }

    private SlideRepository load() {
        SlideRepository repository = new SlideRepository();
        try (MultiPackResourceManager manager = new MultiPackResourceManager(PackType.CLIENT_RESOURCES,
                List.of(pack(pack)))) {
            repository.loadAllSlides(manager);
        }
        return repository;
    }

    @Test
    void emptyAndBrokenEntriesAreSkipped() throws IOException {
        write("en_us", "facts", "{\"entries\":[null,{\"text\":\"  \"},{\"rarity\":0.5},{\"text\":\"A real fact.\"}]}");
        assertEquals(List.of("A real fact."),
                load().getSlidesByCategory("en_us", SlideCategory.FACT).stream().map(Slide::text).toList());
    }

    @Test
    void aMissingOrZeroRarityMeansAnOrdinarySlide() throws IOException {
        write("en_us", "lore", "{\"entries\":[{\"text\":\"plain\"},{\"text\":\"zero\",\"rarity\":0},"
                + "{\"text\":\"negative\",\"rarity\":-2},{\"text\":\"rare\",\"rarity\":0.25}]}");
        assertEquals(List.of(1.0f, 1.0f, 1.0f, 0.25f),
                load().getSlidesByCategory("en_us", SlideCategory.LORE).stream().map(Slide::rarity).toList());
    }

    @Test
    void aBrokenFileOnlyLosesItsOwnCategory() throws IOException {
        write("en_us", "facts", "{ not json");
        write("en_us", "lore", "{\"entries\":[{\"text\":\"Still here.\"}]}");
        SlideRepository repository = load();
        assertEquals(List.of(), repository.getSlidesByCategory("en_us", SlideCategory.FACT));
        assertEquals(1, repository.getSlidesByCategory("en_us", SlideCategory.LORE).size());
    }

    @Test
    void aLanguageWithoutTheCategoryBorrowsEnglish() throws IOException {
        write("en_us", "surreal", "{\"entries\":[{\"text\":\"English dream.\"}]}");
        write("de_de", "lore", "{\"entries\":[{\"text\":\"Deutsche Sage.\"}]}");
        SlideRepository repository = load();
        assertEquals("English dream.", repository.getSlidesByCategory("de_de", SlideCategory.SURREAL).getFirst().text());
        assertEquals("Deutsche Sage.", repository.getSlidesByCategory("de_de", SlideCategory.LORE).getFirst().text());
        assertEquals(List.of(), repository.getSlidesByCategory("de_de", SlideCategory.NIGHTMARE));
    }

    @Test
    void aLanguageWithoutSlidesHasANeutralLengthRange() throws IOException {
        write("en_us", "facts", "{\"entries\":[]}");
        SlideRepository repository = load();
        assertEquals(new SlideRepository.LengthRange(0, 0), repository.lengthRange("en_us"));
        assertEquals(0.5f, repository.lengthRange("en_us").position(40));
    }

    @Test
    void clearingTheCacheForgetsLengthsToo() throws IOException {
        write("en_us", "facts", "{\"entries\":[{\"text\":\"short\"},{\"text\":\"a much longer fact\"}]}");
        SlideRepository repository = load();
        SlideRepository.LengthRange before = repository.lengthRange("en_us");
        repository.clearCache();
        write("en_us", "facts", "{\"entries\":[{\"text\":\"tiny\"},{\"text\":\"the longest fact of them all here\"}]}");
        try (MultiPackResourceManager manager = new MultiPackResourceManager(PackType.CLIENT_RESOURCES,
                List.of(pack(pack)))) {
            repository.loadAllSlides(manager);
        }
        assertEquals(new SlideRepository.LengthRange(4, 33), repository.lengthRange("en_us"));
        assertEquals(new SlideRepository.LengthRange(5, 18), before);
    }
}

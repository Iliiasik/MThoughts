package mt.client.ui.config;

import mt.common.EditorData;
import mt.common.UserSlide;
import mt.config.MidnightThoughtsConfig;
import mt.server.AchievementDefinition;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EditorDraftTest {

    private static EditorDraft draft() {
        EditorData data = new EditorData();
        data.config = MidnightThoughtsConfig.defaults();
        data.slides = new LinkedHashMap<>();
        data.achievements = new ArrayList<>();
        return EditorDraft.of(data);
    }

    @Test
    void aFreshDraftHasNothingToSave() {
        EditorDraft draft = draft();
        assertFalse(draft.dirty());
        assertFalse(draft.touched());
    }

    @Test
    void openingAnEmptyCategoryIsNotAChange() {
        EditorDraft draft = draft();
        draft.slides("de_de", "lore");
        assertFalse(draft.slidesDirty());
    }

    @Test
    void eachPartReportsItsOwnChanges() {
        EditorDraft draft = draft();
        draft.slides("en_us", "facts").add(UserSlide.of("A new thought."));
        assertTrue(draft.slidesDirty());
        assertFalse(draft.configDirty());
        assertFalse(draft.achievementsDirty());

        draft.config.getComfort().scanRadius = 2;
        AchievementDefinition achievement = new AchievementDefinition();
        achievement.id = "night_owl";
        draft.achievements.add(achievement);
        assertTrue(draft.configDirty());
        assertTrue(draft.achievementsDirty());
    }

    @Test
    void changesCarryOnlyWhatChanged() {
        EditorDraft draft = draft();
        draft.slides("en_us", "facts").add(UserSlide.of("A new thought."));
        draft.backup = true;

        EditorData withoutConfig = draft.changes(false);
        assertNull(withoutConfig.config);
        assertNotNull(withoutConfig.slides);
        assertNull(withoutConfig.achievements);
        assertTrue(withoutConfig.backup);
        assertNotNull(draft.changes(true).config);
    }

    @Test
    void editsMadeWhileSavingAreNotLost() {
        EditorDraft draft = draft();
        draft.config.getComfort().scanRadius = 2;
        draft.touch();
        EditorDraft.Snapshot sent = draft.snapshot();
        draft.config.getComfort().scanRadius = 4;

        draft.markSaved(sent);
        assertTrue(draft.dirty(), "the edit after sending is still unsaved");
        assertTrue(draft.touched());
        assertEquals(2, draft.savedConfig().getComfort().scanRadius);
    }

    @Test
    void savingEverythingClearsTheDraft() {
        EditorDraft draft = draft();
        draft.config.getComfort().scanRadius = 2;
        draft.backup = true;
        draft.touch();

        draft.markSaved(draft.snapshot());
        assertFalse(draft.dirty());
        assertFalse(draft.touched());
        assertFalse(draft.backup);
    }
}

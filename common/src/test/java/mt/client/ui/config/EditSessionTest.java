package mt.client.ui.config;

import mt.common.EditorData;
import mt.common.UserSlide;
import mt.config.MidnightThoughtsConfig;
import mt.network.packet.ConfigSnapshotPacket;
import mt.network.packet.EditorUploadPacket;
import mt.network.packet.SaveConfigResultPacket;
import mt.server.AchievementDefinition;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EditSessionTest {

    private static final class FakePort implements EditSession.Port {
        final MidnightThoughtsConfig local = MidnightThoughtsConfig.defaults();
        final List<EditorUploadPacket> uploads = new ArrayList<>();
        final List<MidnightThoughtsConfig> applied = new ArrayList<>();
        int requests;
        int slidesWritten;
        int achievementsWritten;
        int backups;
        boolean host;
        boolean failWrites;
        boolean serverHasMod = true;

        @Override
        public void requestSnapshot() {
            requests++;
        }

        @Override
        public void upload(EditorUploadPacket packet) {
            uploads.add(packet);
        }

        @Override
        public void writeSlides(Map<String, Map<String, List<UserSlide>>> slides) throws IOException {
            if (failWrites) throw new IOException("disk full");
            slidesWritten++;
        }

        @Override
        public void writeAchievements(List<AchievementDefinition> achievements) throws IOException {
            if (failWrites) throw new IOException("disk full");
            achievementsWritten++;
        }

        @Override
        public void backupConfig() {
            backups++;
        }

        @Override
        public void applyConfig(MidnightThoughtsConfig config) {
            applied.add(config);
        }

        @Override
        public MidnightThoughtsConfig localConfig() {
            return local;
        }

        @Override
        public boolean hostsWorld() {
            return host;
        }

        @Override
        public boolean serverHasMod() {
            return serverHasMod;
        }
    }

    private static EditorData data() {
        EditorData data = new EditorData();
        data.config = MidnightThoughtsConfig.defaults();
        data.slides = new LinkedHashMap<>();
        data.achievements = new ArrayList<>();
        return data;
    }

    private static EditSession local(FakePort port) {
        return new EditSession(port, EditorDraft.of(data()), false);
    }

    private static EditSession remote(FakePort port, boolean canEdit) {
        EditSession session = new EditSession(port, EditorDraft.of(data()), true);
        session.start();
        session.onSnapshot(new ConfigSnapshotPacket(1, canEdit, data().toJson()));
        return session;
    }

    private static void addSlide(EditSession session) {
        session.draft().slides("en_us", "facts").add(UserSlide.of("A new thought."));
        session.draft().touch();
    }

    private static void toggleServerOption(EditSession session) {
        MidnightThoughtsConfig.ServerSettings server = session.draft().config.getServer();
        server.resetPhantomTimerForNonSleepers = !server.resetPhantomTimerForNonSleepers;
        session.draft().touch();
    }

    private static int size(EditorData data) {
        return data.toJson().getBytes(StandardCharsets.UTF_8).length;
    }

    private static EditSession atTheEditorLimit(FakePort port) {
        EditorData server = data();
        List<UserSlide> facts = new ArrayList<>(List.of(UserSlide.of("x")));
        server.slides.put("en_us", new LinkedHashMap<>(Map.of("facts", facts)));
        EditSession probe = remote(new FakePort(), true);
        probe.onSnapshot(new ConfigSnapshotPacket(1, true, server.toJson()));
        int missing = ConfigSnapshotPacket.MAX_DATA_LENGTH - size(probe.draft().whole());
        facts.set(0, UserSlide.of("x".repeat(1 + missing)));

        EditSession session = new EditSession(port, EditorDraft.of(data()), true);
        session.start();
        session.onSnapshot(new ConfigSnapshotPacket(1, true, server.toJson()));
        assertEquals(ConfigSnapshotPacket.MAX_DATA_LENGTH, size(session.draft().whole()));
        return session;
    }

    private static void changePersonal(EditSession session) {
        session.draft().config.getPersonal().summaryScale = 3;
        session.draft().touch();
    }

    private static SaveConfigResultPacket result(SaveConfigResultPacket.Status status, int revision) {
        return new SaveConfigResultPacket(status, revision);
    }

    @Test
    void localSaveWritesOnlyWhatChanged() {
        FakePort port = new FakePort();
        EditSession session = local(port);
        addSlide(session);

        assertEquals(EditSession.Outcome.DONE, session.save());
        assertEquals(1, port.slidesWritten);
        assertEquals(0, port.achievementsWritten);
        assertTrue(port.applied.isEmpty(), "the config did not change");
        assertFalse(session.hasUnsavedChanges());
        assertEquals(EditSession.Outcome.IGNORED, session.save(), "nothing left to save");
    }

    @Test
    void touchedButUnchangedSaveWritesNothing() {
        FakePort port = new FakePort();
        EditSession session = local(port);
        session.draft().touch();
        assertFalse(session.hasUnsavedChanges(), "a touch without a change is nothing to lose");

        assertEquals(EditSession.Outcome.DONE, session.save());
        assertEquals(0, port.slidesWritten);
        assertTrue(port.applied.isEmpty());
        assertFalse(session.canSave(true));
    }

    @Test
    void resetAllBacksUpBeforeApplying() {
        FakePort port = new FakePort();
        EditorData changed = data();
        changed.config.getServer().resetPhantomTimerForNonSleepers = false;
        EditSession session = new EditSession(port, EditorDraft.of(changed), false);
        session.resetAll();

        assertEquals(EditSession.Outcome.DONE, session.save());
        assertEquals(1, port.backups);
        assertEquals(1, port.applied.size());
    }

    @Test
    void failedWriteKeepsTheChanges() {
        FakePort port = new FakePort();
        port.failWrites = true;
        EditSession session = local(port);
        addSlide(session);

        assertEquals(EditSession.Outcome.WRITE_FAILED, session.saveAndClose());
        assertTrue(session.hasUnsavedChanges());
    }

    @Test
    void loadingAsksForTheServerSnapshotOnce() {
        FakePort port = new FakePort();
        EditSession session = new EditSession(port, EditorDraft.of(data()), true);
        session.start();
        session.start();

        assertEquals(EditSession.Mode.LOADING, session.mode());
        assertEquals(1, port.requests);
        assertFalse(session.canEdit());
    }

    @Test
    void snapshotDecidesBetweenEditAndReadOnly() {
        assertEquals(EditSession.Mode.EDIT, remote(new FakePort(), true).mode());
        EditSession reader = remote(new FakePort(), false);
        assertEquals(EditSession.Mode.READ_ONLY, reader.mode());
        assertFalse(reader.canEdit());
    }

    @Test
    void brokenSnapshotIsIgnored() {
        FakePort port = new FakePort();
        EditSession session = new EditSession(port, EditorDraft.of(data()), true);
        assertFalse(session.onSnapshot(new ConfigSnapshotPacket(4, true, "not json")));
        assertEquals(EditSession.Mode.LOADING, session.mode());
    }

    @Test
    void snapshotKeepsThePersonalSettingsBeingEdited() {
        FakePort port = new FakePort();
        EditSession session = new EditSession(port, EditorDraft.of(data()), true);
        changePersonal(session);
        session.onSnapshot(new ConfigSnapshotPacket(2, true, data().toJson()));

        assertEquals(3, session.draft().config.getPersonal().summaryScale);
        assertTrue(session.hasUnsavedChanges());
    }

    @Test
    void remoteSaveUploadsAndWaitsForTheServer() {
        FakePort port = new FakePort();
        EditSession session = remote(port, true);
        toggleServerOption(session);

        assertEquals(EditSession.Outcome.SENT, session.save());
        assertFalse(port.uploads.isEmpty());
        assertEquals(1, port.uploads.getFirst().baseRevision());
        assertFalse(port.uploads.getFirst().force());
        assertTrue(session.saving());
        assertFalse(session.canSave(true), "no second save while waiting");

        assertEquals(EditSession.Outcome.DONE, session.onSaveResult(result(SaveConfigResultPacket.Status.SAVED, 2)));
        assertFalse(session.saving());
        assertFalse(session.hasUnsavedChanges());
        assertFalse(session.onRevision(2, false), "own revision is not news");
        assertEquals(1, port.requests);
    }

    @Test
    void savingBeforeClosingClosesOnceTheServerAgrees() {
        FakePort port = new FakePort();
        EditSession session = remote(port, true);
        toggleServerOption(session);

        assertEquals(EditSession.Outcome.SENT, session.saveAndClose());
        assertEquals(EditSession.Outcome.CLOSE, session.onSaveResult(result(SaveConfigResultPacket.Status.SAVED, 2)));
    }

    @Test
    void conflictCanBeOverwrittenWithoutClosing() {
        FakePort port = new FakePort();
        EditSession session = remote(port, true);
        toggleServerOption(session);
        session.saveAndClose();

        assertEquals(EditSession.Outcome.CONFLICT, session.onSaveResult(result(SaveConfigResultPacket.Status.CONFLICT, 5)));
        assertTrue(session.hasUnsavedChanges(), "the edit survives a conflict");
        assertEquals(EditSession.Outcome.SENT, session.overwrite());
        assertTrue(port.uploads.getLast().force());
        assertEquals(EditSession.Outcome.DONE, session.onSaveResult(result(SaveConfigResultPacket.Status.SAVED, 6)),
                "the conflict cancelled the close");
    }

    @Test
    void deniedSaveReloadsTheServerState() {
        FakePort port = new FakePort();
        EditSession session = remote(port, true);
        toggleServerOption(session);
        session.save();

        assertEquals(EditSession.Outcome.DENIED, session.onSaveResult(result(SaveConfigResultPacket.Status.DENIED, 1)));
        assertEquals(EditSession.Mode.LOADING, session.mode());
        assertEquals(2, port.requests);
    }

    @Test
    void invalidSaveIsReported() {
        FakePort port = new FakePort();
        EditSession session = remote(port, true);
        toggleServerOption(session);
        session.save();

        assertEquals(EditSession.Outcome.INVALID, session.onSaveResult(result(SaveConfigResultPacket.Status.INVALID, 1)));
        assertFalse(session.saving());
    }

    @Test
    void newRevisionRefreshesSilentlyWithoutServerEdits() {
        FakePort port = new FakePort();
        EditSession session = remote(port, true);

        assertFalse(session.onRevision(2, false));
        assertEquals(2, port.requests, "a silent refresh asks for the snapshot");
        assertFalse(session.onRevision(3, false), "no second request while one is pending");
        assertEquals(2, port.requests);
    }

    @Test
    void personalEditsDoNotBlockTheSilentRefresh() {
        FakePort port = new FakePort();
        EditSession session = remote(port, true);
        changePersonal(session);

        assertFalse(session.onRevision(2, false));
        assertEquals(2, port.requests);
    }

    @Test
    void aServerWithoutTheModIsNeverAskedAndNothingCanBeEdited() {
        FakePort port = new FakePort();
        port.serverHasMod = false;
        EditSession session = new EditSession(port, EditorDraft.of(data()), true);

        session.start();

        assertEquals(EditSession.Mode.UNAVAILABLE, session.mode());
        assertEquals(0, port.requests);
        assertFalse(session.canEdit());
        assertFalse(session.onRevision(2, false));
        assertEquals(0, port.requests);
    }

    @Test
    void theServerCheckOnlyMattersInAWorld() {
        FakePort port = new FakePort();
        port.serverHasMod = false;

        assertEquals(EditSession.Mode.LOCAL, local(port).mode());
        port.serverHasMod = true;
        assertEquals(EditSession.Mode.LOADING, new EditSession(port, EditorDraft.of(data()), true).mode());
    }

    @Test
    void editsTakenBackRefreshSilently() {
        FakePort port = new FakePort();
        EditSession session = remote(port, true);
        toggleServerOption(session);
        toggleServerOption(session);

        assertFalse(session.onRevision(2, false));
        assertEquals(2, port.requests);
        assertEquals(EditSession.Outcome.DONE, session.save(), "nothing left to send");
        assertTrue(port.uploads.isEmpty());
    }

    @Test
    void serverEditsAskBeforeRefreshing() {
        FakePort port = new FakePort();
        EditSession session = remote(port, true);
        toggleServerOption(session);

        assertTrue(session.onRevision(2, false));
        assertEquals(1, port.requests, "the player decides first");
        assertFalse(session.onRevision(2, true), "never on top of another dialog");
        assertFalse(session.onRevision(1, false), "same revision is not news");
    }

    @Test
    void slideEditsAlsoAskBeforeRefreshing() {
        EditSession session = remote(new FakePort(), true);
        addSlide(session);
        assertTrue(session.onRevision(2, false));
    }

    @Test
    void personalOnlySaveOnAServerStaysLocal() {
        FakePort port = new FakePort();
        EditSession session = remote(port, true);
        changePersonal(session);

        assertEquals(EditSession.Outcome.DONE, session.save());
        assertTrue(port.uploads.isEmpty(), "personal settings never go to the server");
        assertEquals(1, port.applied.size());
        assertEquals(3, port.applied.getFirst().getPersonal().summaryScale);
        assertFalse(session.hasUnsavedChanges());
    }

    @Test
    void readerSavesOnlyPersonalSettings() {
        FakePort port = new FakePort();
        EditSession session = remote(port, false);
        changePersonal(session);

        assertEquals(EditSession.Outcome.DONE, session.save());
        assertTrue(port.uploads.isEmpty());
        assertEquals(1, port.applied.size());
        assertFalse(session.hasUnsavedChanges());
    }

    @Test
    void resetAllOnAServerKeepsThePersonalSettings() {
        FakePort port = new FakePort();
        EditSession session = remote(port, true);
        changePersonal(session);
        session.resetAll();
        assertEquals(3, session.draft().config.getPersonal().summaryScale);

        FakePort hostPort = new FakePort();
        hostPort.host = true;
        EditSession hosted = remote(hostPort, true);
        changePersonal(hosted);
        hosted.resetAll();
        assertEquals(1, hosted.draft().config.getPersonal().summaryScale);
    }

    @Test
    void tooLargeUploadIsRefusedBeforeSending() {
        FakePort port = new FakePort();
        EditSession session = remote(port, true);
        String text = "x".repeat(1000);
        List<UserSlide> slides = session.draft().slides("en_us", "facts");
        int count = EditorUploadPacket.CHUNK_BYTES * EditorUploadPacket.MAX_CHUNKS / text.length() + 10;
        for (int i = 0; i < count; i++) slides.add(UserSlide.of(text + i));
        session.draft().touch();

        assertEquals(EditSession.Outcome.TOO_LARGE, session.saveAndClose());
        assertTrue(port.uploads.isEmpty());
        assertFalse(session.saving());
        assertTrue(session.hasUnsavedChanges());
    }

    @Test
    void aContentEditThatTheEditorCouldNotOpenAgainIsRefused() {
        FakePort port = new FakePort();
        EditSession session = atTheEditorLimit(port);
        session.draft().slides("en_us", "facts").add(UserSlide.of("y"));
        session.draft().touch();

        assertEquals(EditSession.Outcome.TOO_LARGE, session.save());
        assertTrue(port.uploads.isEmpty());
        assertTrue(session.hasUnsavedChanges());
    }

    @Test
    void aSettingsChangeIsSavedEvenWhenTheContentIsAtTheLimit() {
        FakePort port = new FakePort();
        EditSession session = atTheEditorLimit(port);
        toggleServerOption(session);

        assertEquals(EditSession.Outcome.SENT, session.save());
        assertFalse(port.uploads.isEmpty());
    }

    @Test
    void aLocalSettingsChangeIsSavedNextToContentTooLargeForTheEditor() {
        FakePort port = new FakePort();
        EditorData big = data();
        List<UserSlide> facts = new ArrayList<>();
        for (int i = 0; i < ConfigSnapshotPacket.MAX_DATA_LENGTH / 1000 + 10; i++) facts.add(UserSlide.of("z".repeat(1000) + i));
        big.slides.put("en_us", new LinkedHashMap<>(Map.of("facts", facts)));
        EditSession session = new EditSession(port, EditorDraft.of(big), false);
        toggleServerOption(session);

        assertEquals(EditSession.Outcome.DONE, session.save());
        assertEquals(1, port.applied.size());
        assertEquals(0, port.slidesWritten);
    }

    private static String settingsOnly() {
        EditorData settings = new EditorData();
        settings.config = MidnightThoughtsConfig.defaults();
        return settings.toJson();
    }

    @Test
    void aTooLargeSnapshotLoadsTheSettingsAndLocksTheContent() {
        EditSession session = new EditSession(new FakePort(), EditorDraft.of(data()), true);
        session.start();

        assertTrue(session.onSnapshot(ConfigSnapshotPacket.tooLarge(2, true, settingsOnly())));
        assertEquals(EditSession.Mode.EDIT, session.mode());
        assertTrue(session.contentLocked());
        assertTrue(session.draft().slides("en_us", "facts").isEmpty());

        assertTrue(session.onSnapshot(new ConfigSnapshotPacket(3, true, data().toJson())));
        assertFalse(session.contentLocked());
    }

    @Test
    void aLockedSessionNeverUploadsContent() {
        FakePort port = new FakePort();
        EditSession session = new EditSession(port, EditorDraft.of(data()), true);
        session.start();
        session.onSnapshot(ConfigSnapshotPacket.tooLarge(2, true, settingsOnly()));
        session.draft().slides("en_us", "facts").add(UserSlide.of("Would wipe every other slide"));
        session.draft().achievements.add(new AchievementDefinition());
        toggleServerOption(session);

        assertEquals(EditSession.Outcome.SENT, session.save());
        ByteArrayOutputStream joined = new ByteArrayOutputStream();
        for (EditorUploadPacket packet : port.uploads) joined.writeBytes(packet.data());
        EditorData sent = EditorData.fromJson(joined.toString(StandardCharsets.UTF_8));
        assertNotNull(sent);
        assertNotNull(sent.config);
        assertNull(sent.slides);
        assertNull(sent.achievements);
    }

    @Test
    void aSaveRightAtTheEditorLimitIsSent() {
        FakePort port = new FakePort();
        EditSession session = atTheEditorLimit(port);
        session.draft().config.getComfort().scanRadius = 6;
        session.draft().touch();

        assertEquals(EditSession.Outcome.SENT, session.save());
        assertFalse(port.uploads.isEmpty());
        assertTrue(port.uploads.size() <= EditorUploadPacket.MAX_CHUNKS);
    }

    @Test
    void aLocalSaveThatTheEditorCouldNotOpenAgainIsRefused() {
        FakePort port = new FakePort();
        EditSession session = local(port);
        String text = "z".repeat(1000);
        List<UserSlide> slides = session.draft().slides("en_us", "facts");
        for (int i = 0; i < ConfigSnapshotPacket.MAX_DATA_LENGTH / text.length() + 10; i++) slides.add(UserSlide.of(text + i));
        session.draft().touch();

        assertEquals(EditSession.Outcome.TOO_LARGE, session.save());
        assertEquals(0, port.slidesWritten);
        assertTrue(port.applied.isEmpty());
        assertTrue(session.hasUnsavedChanges());
    }

    @Test
    void aSmallSaveIsOnePart() {
        FakePort port = new FakePort();
        EditSession session = remote(port, true);
        toggleServerOption(session);

        assertEquals(EditSession.Outcome.SENT, session.save());
        assertEquals(1, port.uploads.size());
        assertEquals(1, port.uploads.getFirst().total());
    }

    private static EditSession withUploadOf(FakePort port, int bytes) {
        EditSession session = remote(port, true);
        List<UserSlide> slides = session.draft().slides("en_us", "facts");
        slides.add(UserSlide.of("x"));
        int missing = bytes - size(session.draft().changes(false));
        slides.set(0, UserSlide.of("x".repeat(1 + missing)));
        session.draft().touch();
        assertEquals(bytes, size(session.draft().changes(false)));
        return session;
    }

    @Test
    void aSaveOneByteOverAPartSendsThatByteInASecondPart() {
        FakePort port = new FakePort();
        EditSession session = withUploadOf(port, EditorUploadPacket.CHUNK_BYTES + 1);

        assertEquals(EditSession.Outcome.SENT, session.save());
        assertEquals(2, port.uploads.size());
        assertEquals(EditorUploadPacket.CHUNK_BYTES, port.uploads.getFirst().data().length);
        assertEquals(1, port.uploads.get(1).data().length);
    }

    @Test
    void aSaveOfExactlyTwoPartsSendsNoEmptyPart() {
        FakePort port = new FakePort();
        EditSession session = withUploadOf(port, 2 * EditorUploadPacket.CHUNK_BYTES);

        assertEquals(EditSession.Outcome.SENT, session.save());
        assertEquals(2, port.uploads.size());
        for (EditorUploadPacket packet : port.uploads) {
            assertEquals(2, packet.total());
            assertEquals(EditorUploadPacket.CHUNK_BYTES, packet.data().length);
        }
    }

    @Test
    void localDraftIsEditableRightAway() {
        EditSession session = local(new FakePort());
        assertEquals(EditSession.Mode.LOCAL, session.mode());
        assertTrue(session.canEdit());
        assertTrue(remote(new FakePort(), true).canEdit());
    }

    @Test
    void snapshotBringsTheServerContent() {
        EditorData server = data();
        server.slides.computeIfAbsent("en_us", key -> new LinkedHashMap<>())
                .put("facts", new ArrayList<>(List.of(UserSlide.of("From the server."))));
        AchievementDefinition achievement = new AchievementDefinition();
        achievement.id = "night_owl";
        server.achievements.add(achievement);
        EditSession session = new EditSession(new FakePort(), EditorDraft.of(data()), true);

        assertTrue(session.onSnapshot(new ConfigSnapshotPacket(3, true, server.toJson())));
        assertEquals(1, session.draft().slides("en_us", "facts").size());
        assertEquals(1, session.draft().achievements.size());
        assertFalse(session.hasUnsavedChanges());
    }

    @Test
    void snapshotWithoutContentStartsEmpty() {
        EditorData server = data();
        server.slides = null;
        server.achievements = null;
        EditSession session = new EditSession(new FakePort(), EditorDraft.of(data()), true);

        assertTrue(session.onSnapshot(new ConfigSnapshotPacket(3, true, server.toJson())));
        assertTrue(session.draft().slides("en_us", "facts").isEmpty());
        assertTrue(session.draft().achievements.isEmpty());
    }

    @Test
    void snapshotMeasuresPersonalSettingsAgainstTheLocalConfig() {
        FakePort port = new FakePort();
        port.local.getPersonal().summaryScale = 4;
        EditorData mine = data();
        mine.config.getPersonal().summaryScale = 4;
        EditSession session = new EditSession(port, EditorDraft.of(mine), true);
        session.onSnapshot(new ConfigSnapshotPacket(1, true, data().toJson()));

        assertEquals(4, session.draft().config.getPersonal().summaryScale);
        assertFalse(session.hasUnsavedChanges(), "the server's copy of personal settings is not an edit");
    }

    @Test
    void revisionsOnlyMatterOnAServer() {
        FakePort port = new FakePort();
        assertFalse(local(port).onRevision(7, false));
        assertEquals(0, port.requests);

        FakePort readerPort = new FakePort();
        assertFalse(remote(readerPort, false).onRevision(2, false));
        assertEquals(2, readerPort.requests, "readers follow the server silently");
    }

    @Test
    void localConfigChangeIsAppliedWithoutABackup() {
        FakePort port = new FakePort();
        EditSession session = local(port);
        toggleServerOption(session);

        assertEquals(EditSession.Outcome.DONE, session.save());
        assertEquals(1, port.applied.size());
        assertEquals(0, port.backups);
    }

    @Test
    void serverOnlyEditLeavesTheLocalConfigAlone() {
        FakePort port = new FakePort();
        EditSession session = remote(port, true);
        toggleServerOption(session);
        assertEquals(EditSession.Outcome.SENT, session.save());
        assertTrue(port.applied.isEmpty());

        FakePort hostPort = new FakePort();
        hostPort.host = true;
        EditSession hosted = remote(hostPort, true);
        toggleServerOption(hosted);
        assertEquals(EditSession.Outcome.SENT, hosted.save());
        assertTrue(hostPort.applied.isEmpty(), "the server writes the host's config");
    }

    @Test
    void bigSavesAreSplitIntoOrderedChunks() throws IOException {
        FakePort port = new FakePort();
        EditSession session = remote(port, true);
        String text = "y".repeat(1000);
        List<UserSlide> slides = session.draft().slides("en_us", "facts");
        int count = EditorUploadPacket.CHUNK_BYTES * 5 / 2 / text.length();
        for (int i = 0; i < count; i++) slides.add(UserSlide.of(text + i));
        session.draft().touch();

        assertEquals(EditSession.Outcome.SENT, session.save());
        int total = port.uploads.size();
        assertTrue(total > 1);
        ByteArrayOutputStream joined = new ByteArrayOutputStream();
        for (int i = 0; i < total; i++) {
            EditorUploadPacket packet = port.uploads.get(i);
            assertEquals(i, packet.index());
            assertEquals(total, packet.total());
            assertEquals(port.uploads.getFirst().upload(), packet.upload());
            if (i < total - 1) assertEquals(EditorUploadPacket.CHUNK_BYTES, packet.data().length);
            joined.write(packet.data());
        }
        assertEquals((joined.size() + EditorUploadPacket.CHUNK_BYTES - 1) / EditorUploadPacket.CHUNK_BYTES, total);
        EditorData sent = EditorData.fromJson(joined.toString(StandardCharsets.UTF_8));
        assertNotNull(sent);
        assertEquals(count, sent.slides.get("en_us").get("facts").size());
    }
}

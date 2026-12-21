package mt.client.ui.config;

import mt.common.EditorData;
import mt.common.UserSlide;
import mt.config.MidnightThoughtsConfig;
import mt.network.packet.ConfigSnapshotPacket;
import mt.network.packet.EditorUploadPacket;
import mt.network.packet.SaveConfigResultPacket;
import mt.server.AchievementDefinition;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class EditSession {

    enum Mode { LOCAL, LOADING, EDIT, READ_ONLY, UNAVAILABLE }

    enum Outcome { IGNORED, DONE, SENT, CLOSE, WRITE_FAILED, TOO_LARGE, CONFLICT, DENIED, INVALID }

    interface Port {
        void requestSnapshot();

        void upload(EditorUploadPacket packet);

        void writeSlides(Map<String, Map<String, List<UserSlide>>> slides) throws IOException;

        void writeAchievements(List<AchievementDefinition> achievements) throws IOException;

        void backupConfig();

        void applyConfig(MidnightThoughtsConfig config);

        MidnightThoughtsConfig localConfig();

        boolean hostsWorld();

        boolean serverHasMod();
    }

    private static int uploads;

    private final Port port;
    private Mode mode;
    private boolean contentLocked;
    private EditorDraft draft;
    private int revision;
    private boolean requested;
    private boolean saving;
    private boolean closeAfterSave;
    private EditorDraft.Snapshot pending;

    EditSession(Port port, EditorDraft draft, boolean inWorld) {
        this.port = port;
        this.draft = draft;
        this.mode = !inWorld ? Mode.LOCAL
                : port.serverHasMod() ? Mode.LOADING : Mode.UNAVAILABLE;
    }

    Mode mode() {
        return mode;
    }

    EditorDraft draft() {
        return draft;
    }

    boolean saving() {
        return saving;
    }

    boolean canEdit() {
        return mode == Mode.LOCAL || mode == Mode.EDIT;
    }

    boolean contentLocked() {
        return contentLocked;
    }

    boolean canSave(boolean valid) {
        return draft.touched() && !saving && valid;
    }

    boolean hasUnsavedChanges() {
        return draft.touched() && draft.dirty();
    }

    void start() {
        if (mode == Mode.LOADING && !requested) request();
    }

    void refresh() {
        request();
    }

    void reload() {
        mode = Mode.LOADING;
        request();
    }

    private void request() {
        requested = true;
        port.requestSnapshot();
    }

    boolean onSnapshot(ConfigSnapshotPacket packet) {
        requested = false;
        EditorData data = EditorData.fromJson(packet.data());
        if (data == null || data.config == null) return false;
        if (data.slides == null) data.slides = new LinkedHashMap<>();
        if (data.achievements == null) data.achievements = new ArrayList<>();
        data.config.getUi().copyPersonal(port.localConfig().getUi());
        EditorDraft fresh = EditorDraft.of(data);
        fresh.config.getUi().copyPersonal(draft.config.getUi());
        if (fresh.dirty()) fresh.touch();
        draft = fresh;
        revision = packet.revision();
        mode = packet.canEdit() ? Mode.EDIT : Mode.READ_ONLY;
        contentLocked = packet.tooLarge();
        return true;
    }

    boolean onRevision(int latest, boolean busy) {
        if (mode != Mode.EDIT && mode != Mode.READ_ONLY || saving || requested || busy || latest == revision) return false;
        if (serverChanged()) return true;
        refresh();
        return false;
    }

    Outcome onSaveResult(SaveConfigResultPacket packet) {
        saving = false;
        boolean closing = closeAfterSave;
        closeAfterSave = false;
        return switch (packet.status()) {
            case SAVED -> {
                revision = packet.revision();
                if (pending != null) draft.markSaved(pending);
                pending = null;
                yield closing ? Outcome.CLOSE : Outcome.DONE;
            }
            case CONFLICT -> Outcome.CONFLICT;
            case DENIED -> {
                reload();
                yield Outcome.DENIED;
            }
            case INVALID -> Outcome.INVALID;
        };
    }

    Outcome save() {
        return save(false);
    }

    Outcome saveAndClose() {
        return save(true);
    }

    private Outcome save(boolean close) {
        if (saving || !draft.touched()) return Outcome.IGNORED;
        closeAfterSave = close;
        if (!draft.dirty()) {
            draft.markSaved();
            return finish(Outcome.DONE);
        }
        return switch (mode) {
            case LOCAL -> finish(saveLocal());
            case EDIT -> finish(saveRemote(false));
            case LOADING, READ_ONLY, UNAVAILABLE -> {
                savePersonal();
                draft.markSaved();
                yield finish(Outcome.DONE);
            }
        };
    }

    Outcome overwrite() {
        return finish(saveRemote(true));
    }

    private Outcome finish(Outcome outcome) {
        if (outcome != Outcome.SENT) closeAfterSave = false;
        return outcome;
    }

    private Outcome saveLocal() {
        if (tooLargeToEdit()) return Outcome.TOO_LARGE;
        EditorDraft.Snapshot snapshot = draft.snapshot();
        try {
            if (draft.slidesDirty()) port.writeSlides(draft.slides);
            if (draft.achievementsDirty()) port.writeAchievements(draft.achievements);
        } catch (IOException exception) {
            return Outcome.WRITE_FAILED;
        }
        if (draft.configDirty() || draft.backup) {
            if (draft.backup) port.backupConfig();
            port.applyConfig(draft.config);
        }
        draft.markSaved(snapshot);
        return Outcome.DONE;
    }

    private Outcome saveRemote(boolean force) {
        boolean host = port.hostsWorld();
        EditorDraft.Snapshot snapshot = draft.snapshot();
        if (!host && personalDirty()) savePersonal();
        boolean config = draft.backup || (host ? draft.configDirty() : serverConfigChanged());
        if (!config && !draft.slidesDirty() && !draft.achievementsDirty()) {
            draft.markSaved(snapshot);
            return Outcome.DONE;
        }
        if (tooLargeToEdit()) return Outcome.TOO_LARGE;
        EditorData changes = draft.changes(config);
        if (contentLocked) {
            changes.slides = null;
            changes.achievements = null;
        }
        byte[] bytes = changes.toJson().getBytes(StandardCharsets.UTF_8);
        int total = Math.max(1, (bytes.length + EditorUploadPacket.CHUNK_BYTES - 1) / EditorUploadPacket.CHUNK_BYTES);
        saving = true;
        pending = snapshot;
        int upload = ++uploads;
        for (int i = 0; i < total; i++) {
            int start = i * EditorUploadPacket.CHUNK_BYTES;
            byte[] chunk = Arrays.copyOfRange(bytes, start, Math.min(bytes.length, start + EditorUploadPacket.CHUNK_BYTES));
            port.upload(new EditorUploadPacket(upload, i, total, revision, force, chunk));
        }
        return Outcome.SENT;
    }

    private boolean tooLargeToEdit() {
        return (draft.slidesDirty() || draft.achievementsDirty()) && !ConfigSnapshotPacket.fits(draft.whole().toJson());
    }

    void resetAll() {
        MidnightThoughtsConfig fresh = MidnightThoughtsConfig.defaults();
        if (mode == Mode.EDIT && !port.hostsWorld()) fresh.getUi().copyPersonal(draft.config.getUi());
        draft.config = fresh;
        draft.backup = true;
        draft.touch();
    }

    private boolean serverChanged() {
        return draft.backup || draft.slidesDirty() || draft.achievementsDirty() || serverConfigChanged();
    }

    private boolean serverConfigChanged() {
        MidnightThoughtsConfig saved = draft.savedConfig();
        return saved == null || !serverPart(draft.config).equals(serverPart(saved));
    }

    private boolean personalDirty() {
        MidnightThoughtsConfig saved = draft.savedConfig();
        return saved == null || !draft.config.getUi().samePersonal(saved.getUi());
    }

    private void savePersonal() {
        MidnightThoughtsConfig local = port.localConfig().copy();
        local.getUi().copyPersonal(draft.config.getUi());
        port.applyConfig(local);
    }

    private static String serverPart(MidnightThoughtsConfig config) {
        MidnightThoughtsConfig copy = config.copy();
        copy.getUi().copyPersonal(new MidnightThoughtsConfig.UISettings());
        return copy.toJson();
    }
}

package mt.gametest;

import mt.common.EditorData;
import mt.common.LocalizedText;
import mt.common.UserSlide;
import mt.config.MidnightThoughtsConfig;
import mt.network.packet.ConfigRevisionPacket;
import mt.network.packet.ConfigSnapshotPacket;
import mt.network.packet.EditorUploadPacket;
import mt.network.packet.SaveConfigResultPacket;
import mt.network.packet.SyncAchievementsPacket;
import mt.network.packet.SyncConfigPacket;
import mt.network.packet.UserContentPacket;
import mt.server.AchievementDefinition;
import mt.server.AchievementLoader;
import mt.server.ConfigEditing;
import mt.server.UserContentInitializer;
import net.minecraft.server.players.ServerOpListEntry;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@SuppressWarnings("resource")
final class ConfigEditorGameTests {

    private static final String ID = "config_editor";
    private static final int OPERATOR_LEVEL = 4;

    private ConfigEditorGameTests() {}

    private static void withOperator(TestContext ctx, MockPlayer player, Runnable action) {
        ctx.server().getPlayerList().getOps().add(new ServerOpListEntry(player.get().getGameProfile(), OPERATOR_LEVEL, false));
        try {
            action.run();
        } finally {
            ctx.server().getPlayerList().deop(player.get().getGameProfile());
        }
    }

    private static EditorData withRadius(TestContext ctx, int radius) {
        EditorData data = new EditorData();
        data.config = ctx.config().copy();
        data.config.getComfort().scanRadius = radius;
        return data;
    }

    private static int savedRadius() {
        MidnightThoughtsConfig stored = MidnightThoughtsConfig.fromJson(FileGameTests.read(FileGameTests.configFile()));
        return stored == null ? -1 : stored.getComfort().scanRadius;
    }

    private static SaveConfigResultPacket.Status save(MockPlayer player, int revision, boolean force, EditorData data) {
        return ConfigEditing.apply(player.get(), revision, force, data);
    }

    private static int notices(TestContext ctx, MockPlayer player) {
        return ctx.sent(player, ConfigRevisionPacket.class).size();
    }

    private static void notified(TestContext ctx, String what, int steps, int before, int[] counts, MockPlayer... players) {
        ctx.equal(before + steps, ConfigEditing.revision(), "revision after " + what);
        for (int i = 0; i < players.length; i++) {
            ctx.equal(counts[i] + steps, notices(ctx, players[i]), "notices " + players[i].name() + " got after " + what);
            if (steps == 0) continue;
            ctx.equal(ConfigEditing.revision(), ctx.lastSent(players[i], ConfigRevisionPacket.class).revision(),
                    "revision " + players[i].name() + " was told after " + what);
        }
    }

    private static int[] counts(TestContext ctx, MockPlayer... players) {
        int[] counts = new int[players.length];
        for (int i = 0; i < players.length; i++) counts[i] = notices(ctx, players[i]);
        return counts;
    }

    private static final FileTime OLD = FileTime.fromMillis(1_000_000L);

    private static void setOld(Path file) {
        try {
            Files.setLastModifiedTime(file, OLD);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static FileTime modified(Path file) {
        try {
            return Files.getLastModifiedTime(file);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static Map<String, Map<String, List<UserSlide>>> copy(Map<String, Map<String, List<UserSlide>>> slides) {
        Map<String, Map<String, List<UserSlide>>> result = new LinkedHashMap<>();
        slides.forEach((language, categories) -> {
            Map<String, List<UserSlide>> copied = new LinkedHashMap<>();
            categories.forEach((category, entries) -> copied.put(category, new ArrayList<>(entries)));
            result.put(language, copied);
        });
        return result;
    }

    private static EditorData bigSave(TestContext ctx, int radius) {
        EditorData data = withRadius(ctx, radius);
        data.slides = Map.of("en_us", Map.of("facts", List.of(UserSlide.of("z".repeat(UserContentInitializer.MAX_ENTRY_LENGTH)))));
        return data;
    }

    private static byte[][] parts(EditorData data) {
        byte[] bytes = data.toJson().getBytes(StandardCharsets.UTF_8);
        int size = Math.max(1, (bytes.length + 1) / 2);
        return new byte[][]{Arrays.copyOfRange(bytes, 0, size), Arrays.copyOfRange(bytes, size, bytes.length)};
    }

    private static void send(MockPlayer player, byte[][] parts) {
        for (int i = 0; i < parts.length; i++) {
            ConfigEditing.receive(player.get(), new EditorUploadPacket(32, i, parts.length, ConfigEditing.revision(), false, parts[i]));
        }
    }

    private static EditorData lore(String text) {
        EditorData data = new EditorData();
        data.slides = Map.of("en_us", Map.of("lore", List.of(UserSlide.of(text))));
        return data;
    }

    private static EditorData achievement(String id) {
        AchievementDefinition definition = new AchievementDefinition();
        definition.id = id;
        definition.name = LocalizedText.of(id);
        definition.conditions = new AchievementDefinition.Conditions();
        definition.conditions.jumpsMin = 3;
        EditorData data = new EditorData();
        data.achievements = List.of(definition);
        return data;
    }

    static void register(List<TestCatalog.Category> categories, List<GameTestCase> cases) {
        categories.add(new TestCatalog.Category(ID, "In-game config editor", List.of(
                "an operator saves from the editor: the file is written, the config applied and sent to every player, everyone learns the new revision",
                "a player without operator rights is refused and nothing changes",
                "a save made from an old copy is refused as a conflict, a forced save goes through",
                "the snapshot tells each player whether they may edit, content too large for one packet is not sent",
                "snapshot requests are answered at most once a second, the last one is never lost, a returning player never waits",
                "slides and achievements saved from the editor are written and sent to every player, slides lose color codes",
                "a large save sent in parts is put together and applied",
                "every saved change and every reload tells all players the new revision, a refused save tells nobody",
                "a player told about a new revision saves on top of it, a save from before the notice is a conflict",
                "a save writes only the slide files that changed, personal settings stay on the server untouched",
                "reset all keeps a backup, broken or oversized uploads are refused, a new upload replaces an unfinished one",
                "config recreate tells every player the new revision")));

        cases.add(new GameTestCase(ID, "operator_saves", "An operator saves from the editor and everyone gets the new config", 100, ctx -> {
            MockPlayer admin = ctx.join("Admin");
            MockPlayer viewer = ctx.join("Viewer");
            ctx.then(() -> withOperator(ctx, admin, () -> {
                int radius = ctx.config().getComfort().scanRadius == 3 ? 6 : 3;
                int sent = ctx.sent(viewer, SyncConfigPacket.class).size();
                ctx.equal(SaveConfigResultPacket.Status.SAVED,
                        save(admin, ConfigEditing.revision(), false, withRadius(ctx, radius)), "result of the save");
                ctx.equal(radius, ctx.config().getComfort().scanRadius, "scan radius in use");
                ctx.equal(radius, savedRadius(), "scan radius in the file");
                ctx.check(ctx.sent(viewer, SyncConfigPacket.class).size() > sent, "the other player got no new config");
                ctx.equal(ConfigEditing.revision(), ctx.lastSent(viewer, ConfigRevisionPacket.class).revision(),
                        "revision the other player was told about");
            }));
        }));

        cases.add(new GameTestCase(ID, "player_refused", "A player without operator rights cannot save", 100, ctx -> {
            MockPlayer player = ctx.join("Visitor");
            ctx.then(() -> {
                int radius = ctx.config().getComfort().scanRadius;
                ctx.equal(SaveConfigResultPacket.Status.DENIED,
                        save(player, ConfigEditing.revision(), true, withRadius(ctx, radius == 3 ? 6 : 3)),
                        "result of the save");
                ctx.equal(radius, ctx.config().getComfort().scanRadius, "scan radius in use");
                ctx.equal(radius, savedRadius(), "scan radius in the file");
            });
        }));

        cases.add(new GameTestCase(ID, "player_upload_refused", "An upload from a player without operator rights is refused at once", 100, ctx -> {
            MockPlayer player = ctx.join("Visitor");
            ctx.then(() -> {
                int radius = ctx.config().getComfort().scanRadius;
                byte[][] parts = parts(withRadius(ctx, radius == 3 ? 6 : 3));
                ConfigEditing.receive(player.get(), new EditorUploadPacket(9, 0, parts.length, ConfigEditing.revision(), false, parts[0]));
                List<SaveConfigResultPacket> results = ctx.sent(player, SaveConfigResultPacket.class);
                ctx.equal(1, results.size(), "answers to the first part");
                ctx.equal(SaveConfigResultPacket.Status.DENIED, results.getFirst().status(), "result of the upload");
                ctx.equal(radius, ctx.config().getComfort().scanRadius, "scan radius in use");
            });
        }));

        cases.add(new GameTestCase(ID, "old_copy_conflicts", "A save made from an old copy is a conflict until forced", 100, ctx -> {
            MockPlayer admin = ctx.join("Admin");
            ctx.then(() -> withOperator(ctx, admin, () -> {
                int radius = ctx.config().getComfort().scanRadius;
                int other = radius == 3 ? 6 : 3;
                int old = ConfigEditing.revision() - 1;
                ctx.equal(SaveConfigResultPacket.Status.CONFLICT, save(admin, old, false, withRadius(ctx, other)),
                        "result of the save from an old copy");
                ctx.equal(radius, ctx.config().getComfort().scanRadius, "scan radius after the conflict");
                ctx.equal(SaveConfigResultPacket.Status.SAVED, save(admin, old, true, withRadius(ctx, other)),
                        "result of the forced save");
                ctx.equal(other, ctx.config().getComfort().scanRadius, "scan radius after the forced save");
            }));
        }));

        cases.add(new GameTestCase(ID, "snapshot_rights", "The snapshot tells each player whether they may edit", 100, ctx -> {
            MockPlayer admin = ctx.join("Admin");
            MockPlayer viewer = ctx.join("Viewer");
            ctx.then(() -> withOperator(ctx, admin, () -> {
                ConfigEditing.sendSnapshot(admin.get());
                ConfigEditing.sendSnapshot(viewer.get());
                ConfigSnapshotPacket forAdmin = ctx.lastSent(admin, ConfigSnapshotPacket.class);
                ConfigSnapshotPacket forViewer = ctx.lastSent(viewer, ConfigSnapshotPacket.class);
                ctx.check(forAdmin.canEdit(), "the operator may not edit");
                ctx.check(!forViewer.canEdit(), "the player may edit");
                ctx.equal(ConfigEditing.revision(), forAdmin.revision(), "revision in the snapshot");
                ctx.equal(ctx.config().getComfort().scanRadius,
                        ctx.notNull(EditorData.fromJson(forViewer.data()), "the snapshot").config.getComfort().scanRadius, "scan radius in the snapshot");
            }));
        }));

        cases.add(new GameTestCase(ID, "snapshot_too_large", "Content too large for one packet is not sent to the editor", 100, ctx -> {
            MockPlayer admin = ctx.join("Admin");
            ctx.then(() -> withOperator(ctx, admin, () -> {
                String[] entries = new String[ConfigSnapshotPacket.MAX_DATA_LENGTH / UserContentInitializer.MAX_ENTRY_LENGTH];
                Arrays.fill(entries, "я".repeat(UserContentInitializer.MAX_ENTRY_LENGTH));
                ContentGameTests.writeEntries("ru_ru", "facts", entries);
                ConfigEditing.sendSnapshot(admin.get());
                ConfigSnapshotPacket refused = ctx.lastSent(admin, ConfigSnapshotPacket.class);
                ctx.check(refused.tooLarge(), "the snapshot is not marked as too large");
                EditorData settings = ctx.notNull(EditorData.fromJson(refused.data()), "the settings in the refused snapshot");
                ctx.check(settings.config != null, "the refused snapshot carries no settings");
                ctx.check(settings.slides == null && settings.achievements == null, "the refused snapshot still carries content");

                ContentGameTests.writeEntries("ru_ru", "facts", "Короткий сон");
                ConfigEditing.sendSnapshot(admin.get());
                EditorData trimmed = ctx.notNull(EditorData.fromJson(ctx.lastSent(admin, ConfigSnapshotPacket.class).data()),
                        "the snapshot after trimming");
                ctx.equal(List.of(UserSlide.of("Короткий сон")), trimmed.slides.get("ru_ru").get("facts"),
                        "facts in the snapshot after trimming");
            }));
        }));

        cases.add(new GameTestCase(ID, "snapshot_spam", "Snapshot requests are answered at most once a second", 100, ctx -> {
            MockPlayer spammer = ctx.join("Spammer");
            ctx.then(() -> {
                for (int i = 0; i < 10; i++) ConfigEditing.requestSnapshot(spammer.get());
                ctx.equal(1, ctx.sent(spammer, ConfigSnapshotPacket.class).size(), "snapshots sent at once");
            }).idle(15).then(() -> ctx.equal(1, ctx.sent(spammer, ConfigSnapshotPacket.class).size(),
                    "snapshots sent before a second passed")
            ).idle(10).then(() -> ctx.equal(2, ctx.sent(spammer, ConfigSnapshotPacket.class).size(),
                    "snapshots sent a second later")
            ).idle(25).then(() -> ctx.equal(2, ctx.sent(spammer, ConfigSnapshotPacket.class).size(),
                    "snapshots sent after the requests stopped"));
        }));

        cases.add(new GameTestCase(ID, "snapshot_after_rejoin", "A player who comes back is not made to wait for a snapshot", 100, ctx -> {
            MockPlayer first = ctx.join("Returner");
            ctx.then(() -> {
                ConfigEditing.requestSnapshot(first.get());
                MockPlayer back = ctx.rejoin(first, ctx.at(10, 1, 4));
                ConfigEditing.requestSnapshot(back.get());
                ctx.equal(2, ctx.sent(back, ConfigSnapshotPacket.class).size(),
                        "snapshots sent at once before leaving and after coming back");
            });
        }));

        cases.add(new GameTestCase(ID, "content_saves", "Slides and achievements from the editor are saved and sent", 100, ctx -> {
            MockPlayer admin = ctx.join("Admin");
            MockPlayer viewer = ctx.join("Viewer");
            ctx.then(() -> withOperator(ctx, admin, () -> {
                int revision = ConfigEditing.revision();
                EditorData data = new EditorData();
                data.slides = Map.of("en_us", Map.of("lore", List.of(new UserSlide("§bA tower remembers", 0.25f))));
                AchievementDefinition jumper = new AchievementDefinition();
                jumper.id = "tower_jumper";
                jumper.name = LocalizedText.of(Map.of(LocalizedText.ALL, "Tower jumper", "ru_ru", "Tower jumper ru"));
                jumper.conditions = new AchievementDefinition.Conditions();
                jumper.conditions.jumpsMin = 5;
                data.achievements = List.of(jumper);
                ctx.equal(SaveConfigResultPacket.Status.SAVED, save(admin, revision, false, data), "result of the save");
                ctx.check(ConfigEditing.revision() > revision, "the revision did not change");
                ctx.equal(List.of(new UserSlide("A tower remembers", 0.25f)),
                        UserContentInitializer.readAll().get("en_us").get("lore"), "lore in the files without color codes");
                ctx.equal(List.of(new UserSlide("A tower remembers", 0.25f)),
                        ctx.lastSent(viewer, UserContentPacket.class).content().get("en_us:lore"), "lore sent to the player");
                List<AchievementDefinition> saved = AchievementLoader.load();
                ctx.equal(1, saved.size(), "achievements in the file");
                ctx.equal("Tower jumper ru", saved.getFirst().name.get("ru_ru"), "russian name in the file");
                ctx.equal("tower_jumper", ctx.lastSent(viewer, SyncAchievementsPacket.class).achievements().getFirst().id,
                        "achievement sent to the player");
            }));
        }));

        cases.add(new GameTestCase(ID, "upload_in_parts", "A save sent in parts is put together and applied", 100, ctx -> {
            MockPlayer admin = ctx.join("Admin");
            ctx.then(() -> withOperator(ctx, admin, () -> {
                int radius = ctx.config().getComfort().scanRadius == 3 ? 6 : 3;
                EditorData data = withRadius(ctx, radius);
                List<UserSlide> facts = new ArrayList<>();
                for (int i = 0; i < 20; i++) facts.add(UserSlide.of(i + "x".repeat(UserContentInitializer.MAX_ENTRY_LENGTH - 2)));
                data.slides = Map.of("en_us", Map.of("facts", facts));
                byte[] bytes = data.toJson().getBytes(StandardCharsets.UTF_8);
                int size = 4000;
                int total = (bytes.length + size - 1) / size;
                ctx.check(total > 1, "the save fits in one part");
                for (int i = 0; i < total; i++) {
                    byte[] chunk = Arrays.copyOfRange(bytes, i * size, Math.min(bytes.length, (i + 1) * size));
                    ConfigEditing.receive(admin.get(),
                            new EditorUploadPacket(7, i, total, ConfigEditing.revision(), false, chunk));
                }
                ctx.equal(SaveConfigResultPacket.Status.SAVED, ctx.lastSent(admin, SaveConfigResultPacket.class).status(),
                        "result of the save");
                ctx.equal(radius, ctx.config().getComfort().scanRadius, "scan radius in use");
                ctx.equal(20, UserContentInitializer.readAll().get("en_us").get("facts").size(), "facts in the files");
            }));
        }));

        cases.add(new GameTestCase(ID, "revision_on_save", "Saving the settings tells every player the new revision", 100, ctx -> {
            MockPlayer admin = ctx.join("Admin");
            MockPlayer viewer = ctx.join("Viewer");
            ctx.then(() -> withOperator(ctx, admin, () -> {
                int before = ConfigEditing.revision();
                int[] counts = counts(ctx, admin, viewer);
                int radius = ctx.config().getComfort().scanRadius == 3 ? 6 : 3;
                ctx.equal(SaveConfigResultPacket.Status.SAVED, save(admin, before, false, withRadius(ctx, radius)),
                        "result of the save");
                notified(ctx, "a settings save", 1, before, counts, admin, viewer);
            }));
        }));

        cases.add(new GameTestCase(ID, "revision_on_content_save", "Saving slides or achievements alone also moves the revision once", 100, ctx -> {
            MockPlayer admin = ctx.join("Admin");
            MockPlayer viewer = ctx.join("Viewer");
            ctx.then(() -> withOperator(ctx, admin, () -> {
                int before = ConfigEditing.revision();
                int[] counts = counts(ctx, admin, viewer);
                ctx.equal(SaveConfigResultPacket.Status.SAVED, save(admin, before, false, lore("A lantern hums")),
                        "result of the slides save");
                notified(ctx, "a slides save", 1, before, counts, admin, viewer);

                before = ConfigEditing.revision();
                counts = counts(ctx, admin, viewer);
                ctx.equal(SaveConfigResultPacket.Status.SAVED, save(admin, before, false, achievement("lantern_keeper")),
                        "result of the achievements save");
                notified(ctx, "an achievements save", 1, before, counts, admin, viewer);

                before = ConfigEditing.revision();
                counts = counts(ctx, admin, viewer);
                EditorData everything = withRadius(ctx, ctx.config().getComfort().scanRadius == 3 ? 6 : 3);
                everything.slides = lore("A lantern sleeps").slides;
                everything.achievements = achievement("lantern_sleeper").achievements;
                ctx.equal(SaveConfigResultPacket.Status.SAVED, save(admin, before, false, everything),
                        "result of the save with everything");
                notified(ctx, "a save with settings, slides and achievements", 1, before, counts, admin, viewer);
            }));
        }));

        cases.add(new GameTestCase(ID, "revision_on_reload", "Every reload command tells every player the new revision", 100, ctx -> {
            MockPlayer viewer = ctx.join("Viewer");
            ctx.then(() -> {
                for (String part : List.of("config", "achievements", "content")) {
                    int before = ConfigEditing.revision();
                    int[] counts = counts(ctx, viewer);
                    ctx.equal(1, ctx.op("midnightthoughts reload " + part).result(), "result of reload " + part);
                    notified(ctx, "reload " + part, 1, before, counts, viewer);
                }
                int before = ConfigEditing.revision();
                int[] counts = counts(ctx, viewer);
                ctx.equal(1, ctx.op("midnightthoughts reload all").result(), "result of reload all");
                notified(ctx, "reload all", 3, before, counts, viewer);
            });
        }));

        cases.add(new GameTestCase(ID, "no_revision_when_refused", "A refused save does not move the revision or tell anyone", 100, ctx -> {
            MockPlayer admin = ctx.join("Admin");
            MockPlayer visitor = ctx.join("Visitor");
            ctx.then(() -> withOperator(ctx, admin, () -> {
                int before = ConfigEditing.revision();
                int[] counts = counts(ctx, admin, visitor);
                int radius = ctx.config().getComfort().scanRadius == 3 ? 6 : 3;
                ctx.equal(SaveConfigResultPacket.Status.DENIED, save(visitor, before, true, withRadius(ctx, radius)),
                        "result of the save without rights");
                ctx.equal(SaveConfigResultPacket.Status.CONFLICT, save(admin, before - 1, false, withRadius(ctx, radius)),
                        "result of the save from an old copy");
                ctx.equal(SaveConfigResultPacket.Status.INVALID, save(admin, before, false, null),
                        "result of the save that could not be read");
                notified(ctx, "three refused saves", 0, before, counts, admin, visitor);
            }));
        }));

        cases.add(new GameTestCase(ID, "save_after_notice", "A player told about a new revision can save on top of it", 100, ctx -> {
            MockPlayer first = ctx.join("First");
            MockPlayer second = ctx.join("Second");
            ctx.then(() -> withOperator(ctx, first, () -> withOperator(ctx, second, () -> {
                ConfigEditing.sendSnapshot(second.get());
                int opened = ctx.lastSent(second, ConfigSnapshotPacket.class).revision();
                int radius = ctx.config().getComfort().scanRadius == 3 ? 6 : 3;
                ctx.equal(SaveConfigResultPacket.Status.SAVED, save(first, ConfigEditing.revision(), false, withRadius(ctx, radius)),
                        "result of the first save");
                int told = ctx.lastSent(second, ConfigRevisionPacket.class).revision();
                ctx.check(told > opened, "the second operator was not told about the new revision");
                ctx.equal(SaveConfigResultPacket.Status.CONFLICT, save(second, opened, false, lore("Kept editing")),
                        "result of a save from before the notice");
                ConfigEditing.sendSnapshot(second.get());
                ctx.equal(told, ctx.lastSent(second, ConfigSnapshotPacket.class).revision(), "revision in the fresh snapshot");
                ctx.equal(SaveConfigResultPacket.Status.SAVED, save(second, told, false, lore("Loaded the latest")),
                        "result of a save after loading the latest");
            })));
        }));

        cases.add(new GameTestCase(ID, "untouched_slide_files", "A save writes only the slide files that changed", 100, ctx -> {
            MockPlayer admin = ctx.join("Admin");
            ctx.then(() -> withOperator(ctx, admin, () -> {
                Path kept = MidnightThoughtsConfig.getDreamsDir().resolve("ru_ru").resolve("facts.json");
                Path changed = MidnightThoughtsConfig.getDreamsDir().resolve("en_us").resolve("lore.json");
                setOld(kept);
                setOld(changed);
                EditorData data = new EditorData();
                data.slides = copy(UserContentInitializer.readAll());
                data.slides.get("en_us").get("lore").add(UserSlide.of("Only this file changes"));
                ctx.equal(SaveConfigResultPacket.Status.SAVED, save(admin, ConfigEditing.revision(), false, data), "result of the save");
                ctx.equal(OLD, modified(kept), "time of the untouched file");
                ctx.check(!OLD.equals(modified(changed)), "the changed file was not written");
            }));
        }));

        cases.add(new GameTestCase(ID, "personal_settings_kept", "Personal settings in a save from a server player are ignored", 100, ctx -> {
            MockPlayer admin = ctx.join("Admin");
            ctx.then(() -> withOperator(ctx, admin, () -> {
                int scale = ctx.config().getPersonal().summaryScale;
                boolean tooltip = ctx.config().getPersonal().showComfortTooltip;
                EditorData data = withRadius(ctx, ctx.config().getComfort().scanRadius == 3 ? 6 : 3);
                data.config.getPersonal().summaryScale = scale == 2 ? 3 : 2;
                data.config.getPersonal().showComfortTooltip = !tooltip;
                ctx.equal(SaveConfigResultPacket.Status.SAVED, save(admin, ConfigEditing.revision(), false, data), "result of the save");
                ctx.equal(scale, ctx.config().getPersonal().summaryScale, "summary scale on the server");
                ctx.equal(tooltip, ctx.config().getPersonal().showComfortTooltip, "comfort tooltip option on the server");
            }));
        }));

        cases.add(new GameTestCase(ID, "reset_all_backup", "Reset all saved from the editor keeps a backup of the old file", 100, ctx -> {
            MockPlayer admin = ctx.join("Admin");
            ctx.then(() -> withOperator(ctx, admin, () -> {
                Path backup = FileGameTests.configFile().resolveSibling("midnightthoughts.json.backup");
                FileGameTests.delete(backup);
                int old = savedRadius();
                EditorData data = withRadius(ctx, old == 3 ? 6 : 3);
                data.backup = true;
                ctx.equal(SaveConfigResultPacket.Status.SAVED, save(admin, ConfigEditing.revision(), false, data), "result of the save");
                MidnightThoughtsConfig stored = ctx.notNull(MidnightThoughtsConfig.fromJson(FileGameTests.read(backup)), "the backup");
                ctx.equal(old, stored.getComfort().scanRadius, "scan radius in the backup");
                ctx.equal(old == 3 ? 6 : 3, savedRadius(), "scan radius in the new file");
            }));
        }));

        cases.add(new GameTestCase(ID, "upload_out_of_order", "Parts sent out of order are ignored until a proper upload", 100, ctx -> {
            MockPlayer admin = ctx.join("Admin");
            ctx.then(() -> withOperator(ctx, admin, () -> {
                int radius = ctx.config().getComfort().scanRadius == 3 ? 6 : 3;
                byte[][] parts = parts(bigSave(ctx, radius));
                int results = ctx.sent(admin, SaveConfigResultPacket.class).size();
                ConfigEditing.receive(admin.get(), new EditorUploadPacket(11, 1, parts.length, ConfigEditing.revision(), false, parts[1]));
                ctx.equal(results, ctx.sent(admin, SaveConfigResultPacket.class).size(), "answers to a part without a start");
                byte[] whole = bigSave(ctx, radius).toJson().getBytes(StandardCharsets.UTF_8);
                int third = whole.length / 3;
                byte[][] thirds = {Arrays.copyOfRange(whole, 0, third), Arrays.copyOfRange(whole, third, 2 * third),
                        Arrays.copyOfRange(whole, 2 * third, whole.length)};
                int revision = ConfigEditing.revision();
                ConfigEditing.receive(admin.get(), new EditorUploadPacket(12, 0, 3, revision, false, thirds[0]));
                ConfigEditing.receive(admin.get(), new EditorUploadPacket(12, 2, 3, revision, false, thirds[2]));
                ConfigEditing.receive(admin.get(), new EditorUploadPacket(99, 1, 3, revision, false, new byte[]{'x'}));
                ctx.equal(results, ctx.sent(admin, SaveConfigResultPacket.class).size(), "answers to a skipped or foreign part");
                ConfigEditing.receive(admin.get(), new EditorUploadPacket(12, 1, 3, revision, false, thirds[1]));
                ConfigEditing.receive(admin.get(), new EditorUploadPacket(12, 2, 3, revision, false, thirds[2]));
                ctx.equal(SaveConfigResultPacket.Status.SAVED, ctx.lastSent(admin, SaveConfigResultPacket.class).status(), "result of the proper upload");
                ctx.equal(radius, ctx.config().getComfort().scanRadius, "scan radius in use");
            }));
        }));

        cases.add(new GameTestCase(ID, "upload_too_many_parts", "An upload announcing too many parts is refused", 100, ctx -> {
            MockPlayer admin = ctx.join("Admin");
            ctx.then(() -> withOperator(ctx, admin, () -> {
                int radius = ctx.config().getComfort().scanRadius;
                ConfigEditing.receive(admin.get(), new EditorUploadPacket(21, 0, EditorUploadPacket.MAX_CHUNKS + 1,
                        ConfigEditing.revision(), false, new byte[]{1}));
                ctx.equal(SaveConfigResultPacket.Status.INVALID, ctx.lastSent(admin, SaveConfigResultPacket.class).status(), "result of the upload");
                ctx.equal(radius, ctx.config().getComfort().scanRadius, "scan radius after the refused upload");
            }));
        }));

        cases.add(new GameTestCase(ID, "new_upload_replaces_old", "A new upload replaces one that was never finished", 100, ctx -> {
            MockPlayer admin = ctx.join("Admin");
            ctx.then(() -> withOperator(ctx, admin, () -> {
                int first = ctx.config().getComfort().scanRadius == 3 ? 6 : 3;
                int second = first == 3 ? 4 : 2;
                byte[][] abandoned = parts(bigSave(ctx, first));
                ConfigEditing.receive(admin.get(), new EditorUploadPacket(31, 0, abandoned.length, ConfigEditing.revision(), false, abandoned[0]));
                send(admin, parts(bigSave(ctx, second)));
                ctx.equal(SaveConfigResultPacket.Status.SAVED, ctx.lastSent(admin, SaveConfigResultPacket.class).status(), "result of the new upload");
                ctx.equal(second, ctx.config().getComfort().scanRadius, "scan radius from the new upload");
            }));
        }));

        cases.add(new GameTestCase(ID, "snapshot_after_save", "A fresh snapshot carries what was just saved", 100, ctx -> {
            MockPlayer admin = ctx.join("Admin");
            MockPlayer viewer = ctx.join("Viewer");
            ctx.then(() -> withOperator(ctx, admin, () -> {
                ctx.equal(SaveConfigResultPacket.Status.SAVED, save(admin, ConfigEditing.revision(), false, lore("Seen in the snapshot")),
                        "result of the save");
                ctx.equal(SaveConfigResultPacket.Status.SAVED, save(admin, ConfigEditing.revision(), false, achievement("seen_in_snapshot")),
                        "result of the achievement save");
                ConfigEditing.sendSnapshot(viewer.get());
                ConfigSnapshotPacket snapshot = ctx.lastSent(viewer, ConfigSnapshotPacket.class);
                EditorData data = ctx.notNull(EditorData.fromJson(snapshot.data()), "the snapshot");
                ctx.equal(List.of(UserSlide.of("Seen in the snapshot")), data.slides.get("en_us").get("lore"), "lore in the snapshot");
                ctx.check(data.achievements.stream().anyMatch(definition -> "seen_in_snapshot".equals(definition.id)),
                        "the saved achievement is missing from the snapshot");
                ctx.equal(ConfigEditing.revision(), snapshot.revision(), "revision in the snapshot");
            }));
        }));

        cases.add(new GameTestCase(ID, "revision_on_recreate", "Config recreate tells every player the new revision", 100, ctx -> {
            MockPlayer viewer = ctx.join("Viewer");
            ctx.then(() -> {
                int before = ConfigEditing.revision();
                int[] counts = counts(ctx, viewer);
                ctx.equal(1, ctx.op("midnightthoughts config recreate").result(), "result of config recreate");
                notified(ctx, "config recreate", 1, before, counts, viewer);
            });
        }));
    }
}

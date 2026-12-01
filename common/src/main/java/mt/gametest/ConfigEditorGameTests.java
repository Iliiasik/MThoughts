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

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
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
                "the snapshot tells each player whether they may edit",
                "slides and achievements saved from the editor are written and sent to every player, slides lose color codes",
                "a large save sent in parts is put together and applied",
                "every saved change and every reload tells all players the new revision, a refused save tells nobody",
                "a player told about a new revision saves on top of it, a save from before the notice is a conflict")));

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
                ctx.equal("Tower jumper ru", saved.get(0).name.get("ru_ru"), "russian name in the file");
                ctx.equal("tower_jumper", ctx.lastSent(viewer, SyncAchievementsPacket.class).achievements().get(0).id,
                        "achievement sent to the player");
            }));
        }));

        cases.add(new GameTestCase(ID, "upload_in_parts", "A save sent in parts is put together and applied", 100, ctx -> {
            MockPlayer admin = ctx.join("Admin");
            ctx.then(() -> withOperator(ctx, admin, () -> {
                int radius = ctx.config().getComfort().scanRadius == 3 ? 6 : 3;
                EditorData data = withRadius(ctx, radius);
                data.slides = Map.of("en_us", Map.of("facts", List.of(UserSlide.of("x".repeat(UserContentInitializer.MAX_ENTRY_LENGTH)),
                        UserSlide.of("y".repeat(UserContentInitializer.MAX_ENTRY_LENGTH)))));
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
                ctx.equal(2, UserContentInitializer.readAll().get("en_us").get("facts").size(), "facts in the files");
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
    }
}

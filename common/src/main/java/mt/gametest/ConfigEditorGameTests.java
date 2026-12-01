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

    static void register(List<TestCatalog.Category> categories, List<GameTestCase> cases) {
        categories.add(new TestCatalog.Category(ID, "In-game config editor", List.of(
                "an operator saves from the editor: the file is written, the config applied and sent to every player, everyone learns the new revision",
                "a player without operator rights is refused and nothing changes",
                "a save made from an old copy is refused as a conflict, a forced save goes through",
                "the snapshot tells each player whether they may edit",
                "slides and achievements saved from the editor are written and sent to every player, slides lose color codes",
                "a large save sent in parts is put together and applied")));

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
    }
}

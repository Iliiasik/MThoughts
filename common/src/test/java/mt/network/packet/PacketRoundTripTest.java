package mt.network.packet;

import io.netty.buffer.Unpooled;
import mt.common.LocalizedText;
import mt.common.UserSlide;
import mt.server.AchievementDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PacketRoundTripTest {

    private static FriendlyByteBuf buffer() {
        return new FriendlyByteBuf(Unpooled.buffer());
    }

    private static void assertFullyConsumed(FriendlyByteBuf buf) {
        assertEquals(0, buf.readableBytes(),
                "decode did not consume the whole buffer, encode and decode are out of sync");
    }

    private static PlayerSleepStatePacket roundTrip(PlayerSleepStatePacket packet) {
        FriendlyByteBuf buf = buffer();
        packet.write(buf);
        PlayerSleepStatePacket decoded = PlayerSleepStatePacket.read(buf);
        assertFullyConsumed(buf);
        return decoded;
    }

    private static MoonPhasePacket roundTrip(MoonPhasePacket packet) {
        FriendlyByteBuf buf = buffer();
        packet.write(buf);
        MoonPhasePacket decoded = MoonPhasePacket.read(buf);
        assertFullyConsumed(buf);
        return decoded;
    }

    private static SleepingPlayersPacket roundTrip(SleepingPlayersPacket packet) {
        FriendlyByteBuf buf = buffer();
        packet.write(buf);
        SleepingPlayersPacket decoded = SleepingPlayersPacket.read(buf);
        assertFullyConsumed(buf);
        return decoded;
    }

    private static UserContentPacket roundTrip(UserContentPacket packet) {
        FriendlyByteBuf buf = buffer();
        packet.write(buf);
        UserContentPacket decoded = UserContentPacket.read(buf);
        assertFullyConsumed(buf);
        return decoded;
    }

    private static SyncAchievementsPacket roundTrip(SyncAchievementsPacket packet) {
        FriendlyByteBuf buf = buffer();
        packet.write(buf);
        SyncAchievementsPacket decoded = SyncAchievementsPacket.read(buf);
        assertFullyConsumed(buf);
        return decoded;
    }

    private static ComfortInfoPacket roundTrip(ComfortInfoPacket packet) {
        FriendlyByteBuf buf = buffer();
        packet.write(buf);
        ComfortInfoPacket decoded = ComfortInfoPacket.read(buf);
        assertFullyConsumed(buf);
        return decoded;
    }

    private static AchievementDefinition definition(String id, String name, String tooltip) {
        AchievementDefinition definition = new AchievementDefinition();
        definition.id = id;
        definition.name = LocalizedText.of(name);
        definition.tooltip = tooltip == null ? null : LocalizedText.of(tooltip);
        return definition;
    }

    @Test
    void sleepStateRoundTripsWithDistinctValues() {
        PlayerSleepStatePacket packet = new PlayerSleepStatePacket(true, 3, 1200, 2400, false, true);

        PlayerSleepStatePacket decoded = roundTrip(packet);

        assertEquals(packet, decoded);
        assertTrue(decoded.active());
        assertEquals(3, decoded.level());
        assertEquals(1200, decoded.ticksRemaining());
        assertEquals(2400, decoded.totalTicks());
        assertFalse(decoded.nightmareMode());
        assertTrue(decoded.mvp());
    }

    @Test
    void sleepStateFlagsAreNeverSwapped() {
        assertEquals(new PlayerSleepStatePacket(true, 1, 2, 3, false, false),
                roundTrip(new PlayerSleepStatePacket(true, 1, 2, 3, false, false)));
        assertEquals(new PlayerSleepStatePacket(false, 1, 2, 3, true, false),
                roundTrip(new PlayerSleepStatePacket(false, 1, 2, 3, true, false)));
        assertEquals(new PlayerSleepStatePacket(false, 1, 2, 3, false, true),
                roundTrip(new PlayerSleepStatePacket(false, 1, 2, 3, false, true)));
    }

    @Test
    void sleepStateCountersAreNeverSwapped() {
        PlayerSleepStatePacket decoded = roundTrip(new PlayerSleepStatePacket(true, 1, 2, 3, true, true));

        assertEquals(1, decoded.level());
        assertEquals(2, decoded.ticksRemaining());
        assertEquals(3, decoded.totalTicks());
    }

    @Test
    void sleepStateHandlesEveryLevel() {
        for (int level = 1; level <= 5; level++) {
            PlayerSleepStatePacket packet = new PlayerSleepStatePacket(true, level, 100, 200, false, false);
            assertEquals(packet, roundTrip(packet));
        }
    }

    @Test
    void sleepStateCarriesNoEffectPhase() {
        assertEquals(6, PlayerSleepStatePacket.class.getRecordComponents().length,
                "the client never reads an effect phase, it must not travel over the wire");
    }

    @Test
    void sleepStateWireFormatHasTheExpectedSize() {
        FriendlyByteBuf buf = buffer();
        new PlayerSleepStatePacket(true, 1, 2, 3, false, true).write(buf);

        assertEquals(3 + 3 * 4, buf.readableBytes(),
                "wire format changed, bump the protocol version before shipping this");
    }

    @Test
    void moonPhaseRoundTripsForEveryPhase() {
        for (int phase = 0; phase < 8; phase++) {
            assertEquals(phase, roundTrip(new MoonPhasePacket(phase)).moonPhase());
        }
    }

    @Test
    void moonPhaseRoundTripsForOutOfRangeValues() {
        for (int phase : new int[]{-1, 8, 99, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            assertEquals(phase, roundTrip(new MoonPhasePacket(phase)).moonPhase());
        }
    }

    @Test
    void sleepingPlayersCountsAreNeverSwapped() {
        SleepingPlayersPacket decoded = roundTrip(new SleepingPlayersPacket(2, 7));

        assertEquals(2, decoded.sleepingCount());
        assertEquals(7, decoded.totalPlayers());
    }

    @Test
    void sleepingPlayersHandlesAnEmptyServer() {
        assertEquals(new SleepingPlayersPacket(0, 0), roundTrip(new SleepingPlayersPacket(0, 0)));
    }

    @Test
    void requestMoonPhaseCarriesNoPayload() {
        FriendlyByteBuf buf = buffer();
        new RequestMoonPhasePacket().write(buf);

        assertEquals(0, buf.readableBytes(), "the request packet must carry no payload");
    }

    @Test
    void userContentRoundTripsAMultiCategoryMap() {
        Map<String, List<UserSlide>> content = new LinkedHashMap<>();
        content.put("facts", List.of(UserSlide.of("first fact"), new UserSlide("second fact", 0.25f)));
        content.put("lore", List.of(UserSlide.of("a piece of lore")));
        content.put("nightmares", List.of());

        UserContentPacket decoded = roundTrip(new UserContentPacket(content));

        assertEquals(content, decoded.content());
        assertEquals(List.of(UserSlide.of("first fact"), new UserSlide("second fact", 0.25f)), decoded.content().get("facts"));
        assertTrue(decoded.content().get("nightmares").isEmpty());
    }

    @Test
    void userContentRoundTripsAnEmptyMap() {
        assertTrue(roundTrip(new UserContentPacket(Map.of())).content().isEmpty());
    }

    @Test
    void userContentRoundTripsUnicodeAndLongEntries() {
        Map<String, List<UserSlide>> content = new LinkedHashMap<>();
        content.put("facts", List.of(UserSlide.of("Кошки спят 70% жизни"), UserSlide.of("猫は一日の70%を眠る")));
        content.put("surreal", List.of(UserSlide.of("a".repeat(4000))));

        assertEquals(content, roundTrip(new UserContentPacket(content)).content());
    }

    @Test
    void userContentRoundTripsALargePayload() {
        Map<String, List<UserSlide>> content = new LinkedHashMap<>();
        for (String category : new String[]{"facts", "lore", "nightmares", "special", "surreal"}) {
            List<UserSlide> entries = new ArrayList<>();
            for (int i = 0; i < 250; i++) {
                entries.add(new UserSlide(category + " entry number " + i, 0.5f + i / 1000.0f));
            }
            content.put(category, entries);
        }

        UserContentPacket decoded = roundTrip(new UserContentPacket(content));

        assertEquals(content, decoded.content());
        assertEquals(5, decoded.content().size());
    }

    @Test
    void achievementsRoundTripFieldByField() {
        List<AchievementDefinition> original = List.of(
                definition("first", "First Sleep", "Sleep for the first time"),
                definition("second", "Second Wind", "Another tooltip"));

        List<AchievementDefinition> decoded =
                roundTrip(new SyncAchievementsPacket(original)).achievements();

        assertEquals(2, decoded.size());
        for (int i = 0; i < original.size(); i++) {
            assertEquals(original.get(i).id, decoded.get(i).id);
            assertEquals(original.get(i).name, decoded.get(i).name);
            assertEquals(original.get(i).tooltip, decoded.get(i).tooltip);
        }
    }

    @Test
    void achievementsRoundTripAnEmptyList() {
        assertTrue(roundTrip(new SyncAchievementsPacket(List.of())).achievements().isEmpty());
    }

    @Test
    void aNullTooltipStaysNull() {
        List<AchievementDefinition> decoded =
                roundTrip(new SyncAchievementsPacket(List.of(definition("id", "Name", null)))).achievements();

        assertNull(decoded.get(0).tooltip);
        assertEquals("id", decoded.get(0).id);
        assertEquals(LocalizedText.of("Name"), decoded.get(0).name);
    }

    @Test
    void namesInSeveralLanguagesRoundTrip() {
        AchievementDefinition definition = definition("id", "Name", null);
        definition.name = LocalizedText.of(Map.of(LocalizedText.ALL, "Name", "ru_ru", "Имя"));
        definition.tooltip = LocalizedText.of(Map.of("de_de", "Hinweis"));

        AchievementDefinition decoded = roundTrip(new SyncAchievementsPacket(List.of(definition))).achievements().get(0);

        assertEquals(definition.name, decoded.name);
        assertEquals("Имя", decoded.name.get("ru_ru"));
        assertEquals("Name", decoded.name.get("fr_fr"));
        assertEquals("Hinweis", decoded.tooltip.get("en_us"));
    }

    @Test
    void anEmptyTooltipArrivesAsNull() {
        List<AchievementDefinition> decoded =
                roundTrip(new SyncAchievementsPacket(List.of(definition("id", "Name", "")))).achievements();

        assertNull(decoded.get(0).tooltip,
                "an empty tooltip is indistinguishable from a missing one on the wire");
    }

    @Test
    void conditionsAreNotSentToTheClient() {
        AchievementDefinition definition = definition("id", "Name", "Tooltip");
        definition.conditions = new AchievementDefinition.Conditions();
        definition.conditions.mobsKilledMin = 10;

        List<AchievementDefinition> decoded =
                roundTrip(new SyncAchievementsPacket(List.of(definition))).achievements();

        assertNull(decoded.get(0).conditions, "unlock conditions must stay on the server");
    }

    @Test
    void achievementOrderIsPreserved() {
        List<AchievementDefinition> original = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            original.add(definition("id_" + i, "Name " + i, "Tooltip " + i));
        }

        List<AchievementDefinition> decoded =
                roundTrip(new SyncAchievementsPacket(original)).achievements();

        for (int i = 0; i < 100; i++) {
            assertEquals("id_" + i, decoded.get(i).id, "achievement order changed at index " + i);
        }
    }

    @Test
    void everyPacketSurvivesRepeatedRoundTrips() {
        PlayerSleepStatePacket wellRested = new PlayerSleepStatePacket(true, 4, 900, 1800, true, false);
        MoonPhasePacket moon = new MoonPhasePacket(5);
        SleepingPlayersPacket sleeping = new SleepingPlayersPacket(3, 9);

        for (int i = 0; i < 20_000; i++) {
            wellRested = roundTrip(wellRested);
            moon = roundTrip(moon);
            sleeping = roundTrip(sleeping);
        }

        assertEquals(new PlayerSleepStatePacket(true, 4, 900, 1800, true, false), wellRested);
        assertEquals(new MoonPhasePacket(5), moon);
        assertEquals(new SleepingPlayersPacket(3, 9), sleeping);
    }

    @Test
    void comfortRequestCarriesThePosition() {
        BlockPos pos = new BlockPos(-123, 64, 98765);
        FriendlyByteBuf buf = buffer();
        new RequestComfortPacket(pos).write(buf);
        assertEquals(pos, RequestComfortPacket.read(buf).pos());
        assertFullyConsumed(buf);
    }

    @Test
    void comfortInfoRoundTripsWithNegativeWeights() {
        ComfortInfoPacket packet = new ComfortInfoPacket(new BlockPos(5, -40, 7), -2, 0b10100101,
                List.of(1, 2, 0, 1, 3, -1, -4, -10), true, false);
        assertEquals(packet, roundTrip(packet));
    }

    @Test
    void configRevisionSurvivesTheTrip() {
        FriendlyByteBuf buf = buffer();
        new ConfigRevisionPacket(417).write(buf);
        ConfigRevisionPacket decoded = ConfigRevisionPacket.read(buf);
        assertFullyConsumed(buf);
        assertEquals(417, decoded.revision());
    }

    @Test
    void comfortInfoReportsEveryFoundCategory() {
        ComfortInfoPacket packet = roundTrip(new ComfortInfoPacket(BlockPos.ZERO, 3, 0b101, List.of(1, 1, 1), false, true));
        assertTrue(packet.has(0));
        assertFalse(packet.has(1));
        assertTrue(packet.has(2));
        assertTrue(packet.sleepBlocked());
    }

    @Test
    void editorPacketsSurviveTheWire() {
        FriendlyByteBuf buf = buffer();
        new ConfigSnapshotPacket(41, true, "{\"config\":{}}").write(buf);
        assertEquals(new ConfigSnapshotPacket(41, true, "{\"config\":{}}"), ConfigSnapshotPacket.read(buf));
        assertFullyConsumed(buf);

        buf = buffer();
        ConfigSnapshotPacket.tooLarge(42, false, "{\"config\":{}}").write(buf);
        ConfigSnapshotPacket refused = ConfigSnapshotPacket.read(buf);
        assertFullyConsumed(buf);
        assertEquals(new ConfigSnapshotPacket(42, false, true, "{\"config\":{}}"), refused);
        assertFalse(new ConfigSnapshotPacket(1, true, "{}").tooLarge());

        for (SaveConfigResultPacket.Status status : SaveConfigResultPacket.Status.values()) {
            buf = buffer();
            new SaveConfigResultPacket(status, 7).write(buf);
            assertEquals(new SaveConfigResultPacket(status, 7), SaveConfigResultPacket.read(buf));
            assertFullyConsumed(buf);
        }

        buf = buffer();
        new RequestConfigSnapshotPacket().write(buf);
        assertFullyConsumed(buf);
    }

    @Test
    void snapshotsThatFitAreSentWhole() {
        String largest = "x".repeat(ConfigSnapshotPacket.MAX_DATA_LENGTH);
        assertTrue(ConfigSnapshotPacket.fits(largest));

        FriendlyByteBuf buf = buffer();
        new ConfigSnapshotPacket(1, true, largest).write(buf);
        assertEquals(largest, ConfigSnapshotPacket.read(buf).data());
        assertFullyConsumed(buf);
    }

    @Test
    void snapshotsAreMeasuredInBytesNotLetters() {
        assertFalse(ConfigSnapshotPacket.fits("x".repeat(ConfigSnapshotPacket.MAX_DATA_LENGTH + 1)));
        assertFalse(ConfigSnapshotPacket.fits("я".repeat(ConfigSnapshotPacket.MAX_DATA_LENGTH / 2 + 1)));
        assertTrue(ConfigSnapshotPacket.fits("я".repeat(ConfigSnapshotPacket.MAX_DATA_LENGTH / 2)));
    }

    @Test
    void aFullUploadPartFitsTheVanillaLimitForClientPackets() {
        FriendlyByteBuf buf = buffer();
        new EditorUploadPacket(Integer.MAX_VALUE, EditorUploadPacket.MAX_CHUNKS - 1, EditorUploadPacket.MAX_CHUNKS,
                Integer.MAX_VALUE, true, new byte[EditorUploadPacket.CHUNK_BYTES]).write(buf);
        assertTrue(buf.readableBytes() + 1 <= 32767, buf.readableBytes() + " bytes do not fit one client packet");
    }

    @Test
    void uploadPartsAllowExactlyWhatTheEditorCanOpen() {
        assertEquals(partsFor(ConfigSnapshotPacket.MAX_DATA_LENGTH), EditorUploadPacket.MAX_CHUNKS);
    }

    private static int partsFor(int bytes) {
        int parts = 0;
        for (int sent = 0; sent < bytes; sent += EditorUploadPacket.CHUNK_BYTES) parts++;
        return parts;
    }

    @Test
    void uploadPartsKeepEveryByte() {
        byte[] data = new byte[EditorUploadPacket.CHUNK_BYTES];
        for (int i = 0; i < data.length; i++) data[i] = (byte) (i * 31);
        FriendlyByteBuf buf = buffer();
        new EditorUploadPacket(3, 2, 5, 9, true, data).write(buf);
        EditorUploadPacket decoded = EditorUploadPacket.read(buf);
        assertFullyConsumed(buf);
        assertEquals(List.of(3, 2, 5, 9, true), List.of(decoded.upload(), decoded.index(), decoded.total(),
                decoded.baseRevision(), decoded.force()));
        assertArrayEquals(data, decoded.data(), "a full part changed on the wire");
    }
}

package mt.network.packet;

import mt.network.MTPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public record DailySummaryPacket(List<PlayerDailySummary> summaries) implements MTPacket {
    public static final Type<DailySummaryPacket> TYPE = MTPacket.type("daily_summary");
    public static final StreamCodec<FriendlyByteBuf, DailySummaryPacket> CODEC = MTPacket.codec(DailySummaryPacket::read);

    public static DailySummaryPacket read(FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        List<PlayerDailySummary> summaries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            summaries.add(PlayerDailySummary.decode(buf));
        }
        return new DailySummaryPacket(summaries);
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(summaries().size());
        for (PlayerDailySummary summary : summaries()) {
            PlayerDailySummary.encode(buf, summary);
        }
    }

    @Override
    public @NotNull Type<DailySummaryPacket> type() {
        return TYPE;
    }

    public record PlayerDailySummary(String playerName, int blocksDestroyed, int distanceWalked,
            int mobsKilled, int deaths, int jumps, int damageDealt,
            int day, boolean isMvp,
            List<String> achievements,
            int experience, int wellRestedLevel) {

        public static PlayerDailySummary decode(FriendlyByteBuf buf) {
            String playerName = buf.readUtf();
            int blocksDestroyed = clampValue(buf.readVarInt());
            int distanceWalked = clampValue(buf.readVarInt());
            int mobsKilled = clampValue(buf.readVarInt());
            int deaths = clampValue(buf.readVarInt());
            int jumps = clampValue(buf.readVarInt());
            int damageDealt = clampValue(buf.readVarInt());
            int day = clampValue(buf.readVarInt());
            boolean isMvp = buf.readBoolean();
            int achievementCount = buf.readVarInt();
            List<String> achievements = new ArrayList<>(achievementCount);
            for (int i = 0; i < achievementCount; i++) {
                achievements.add(buf.readUtf());
            }
            int experience = clampValue(buf.readVarInt());
            int wellRestedLevel = clampValue(buf.readVarInt());
            return new PlayerDailySummary(playerName, blocksDestroyed, distanceWalked, mobsKilled,
                    deaths, jumps, damageDealt, day, isMvp, achievements, experience, wellRestedLevel);
        }

        public static void encode(FriendlyByteBuf buf, PlayerDailySummary summary) {
            buf.writeUtf(summary.playerName());
            buf.writeVarInt(clampValue(summary.blocksDestroyed()));
            buf.writeVarInt(clampValue(summary.distanceWalked()));
            buf.writeVarInt(clampValue(summary.mobsKilled()));
            buf.writeVarInt(clampValue(summary.deaths()));
            buf.writeVarInt(clampValue(summary.jumps()));
            buf.writeVarInt(clampValue(summary.damageDealt()));
            buf.writeVarInt(clampValue(summary.day()));
            buf.writeBoolean(summary.isMvp());
            buf.writeVarInt(summary.achievements().size());
            for (String achievement : summary.achievements()) {
                buf.writeUtf(achievement);
            }
            buf.writeVarInt(clampValue(summary.experience()));
            buf.writeVarInt(clampValue(summary.wellRestedLevel()));
        }

        private static int clampValue(int value) {
            return value < 0 ? 0 : Math.min(value, Integer.MAX_VALUE / 2);
        }
    }
}

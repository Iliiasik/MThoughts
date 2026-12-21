package mt.network.packet;

import mt.network.MTPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public record MoonPhasePacket(int moonPhase) implements MTPacket {
    public static final Type<MoonPhasePacket> TYPE = MTPacket.type("moon_phase");
    public static final StreamCodec<FriendlyByteBuf, MoonPhasePacket> CODEC = MTPacket.codec(MoonPhasePacket::read);

    public static MoonPhasePacket read(FriendlyByteBuf buf) {
        return new MoonPhasePacket(buf.readVarInt());
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(moonPhase());
    }

    public static MoonPhasePacket current(MinecraftServer server) {
        ServerLevel overworld = server.getLevel(Level.OVERWORLD);
        return new MoonPhasePacket(overworld != null ? (int) (overworld.getOverworldClockTime() / 24000L % 8L) : 0);
    }

    @Override
    public @NotNull Type<MoonPhasePacket> type() {
        return TYPE;
    }
}

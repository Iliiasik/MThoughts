package mt.network.packet;

import mt.network.MTPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.NotNull;

public record SleepingPlayersPacket(int sleepingCount, int totalPlayers) implements MTPacket {
    public static final Type<SleepingPlayersPacket> TYPE = MTPacket.type("sleeping_players");
    public static final StreamCodec<FriendlyByteBuf, SleepingPlayersPacket> CODEC = MTPacket.codec(SleepingPlayersPacket::read);

    public static SleepingPlayersPacket read(FriendlyByteBuf buf) {
        return new SleepingPlayersPacket(buf.readInt(), buf.readInt());
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeInt(sleepingCount());
        buf.writeInt(totalPlayers());
    }

    @Override
    public @NotNull Type<SleepingPlayersPacket> type() {
        return TYPE;
    }
}

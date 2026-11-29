package mt.api.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.Event;

@SuppressWarnings("unused")
public class RecordBrokenEvent extends Event {
    private final ServerPlayer player;
    private final String stat;
    private final int value;

    public RecordBrokenEvent(ServerPlayer player, String stat, int value) {
        this.player = player;
        this.stat = stat;
        this.value = value;
    }

    public ServerPlayer getPlayer() { return player; }
    public String getStat() { return stat; }
    public int getValue() { return value; }
}

package mt.integration.kubejs.event;

import dev.latvian.mods.kubejs.event.EventJS;
import net.minecraft.server.level.ServerPlayer;

@SuppressWarnings("unused")
public class RecordBrokenKubeEvent extends EventJS {
    private final ServerPlayer player;
    private final String stat;
    private final int value;

    public RecordBrokenKubeEvent(ServerPlayer player, String stat, int value) {
        this.player = player;
        this.stat = stat;
        this.value = value;
    }

    public ServerPlayer getPlayer() { return player; }
    public String getStat() { return stat; }
    public int getValue() { return value; }
}

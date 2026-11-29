package mt.integration.kubejs.event;

import dev.latvian.mods.kubejs.event.EventJS;
import net.minecraft.server.level.ServerPlayer;

@SuppressWarnings("unused")
public class SleepBlockedKubeEvent extends EventJS {
    private final ServerPlayer player;
    private final int comfortLevel;
    private boolean blocked;

    public SleepBlockedKubeEvent(ServerPlayer player, int comfortLevel, boolean blocked) {
        this.player = player;
        this.comfortLevel = comfortLevel;
        this.blocked = blocked;
    }

    public ServerPlayer getPlayer() { return player; }
    public int getComfortLevel() { return comfortLevel; }
    public boolean isBlocked() { return blocked; }
    public void setBlocked(boolean blocked) { this.blocked = blocked; }
}

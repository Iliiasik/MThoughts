package mt.api.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.Event;

@SuppressWarnings("unused")
public class SleepBlockedEvent extends Event {
    private final ServerPlayer player;
    private final int comfortLevel;
    private boolean blocked = true;

    public SleepBlockedEvent(ServerPlayer player, int comfortLevel) {
        this.player = player;
        this.comfortLevel = comfortLevel;
    }

    public ServerPlayer getPlayer() { return player; }
    public int getComfortLevel() { return comfortLevel; }
    public boolean isBlocked() { return blocked; }
    public void setBlocked(boolean blocked) { this.blocked = blocked; }
}

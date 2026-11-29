package mt.integration.kubejs.event;

import dev.latvian.mods.kubejs.event.EventJS;
import net.minecraft.server.level.ServerPlayer;

@SuppressWarnings("unused")
public class SleepBlockedKubeEvent extends EventJS {
    private final mt.api.event.SleepBlockedEvent event;

    public SleepBlockedKubeEvent(mt.api.event.SleepBlockedEvent event) {
        this.event = event;
    }

    public ServerPlayer getPlayer() { return event.getPlayer(); }
    public int getComfortLevel() { return event.getComfortLevel(); }
    public boolean isBlocked() { return event.isBlocked(); }
    public void setBlocked(boolean blocked) { event.setBlocked(blocked); }
}

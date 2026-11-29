package mt.api.event;

import mt.common.NightResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.Event;

@SuppressWarnings("unused")
public class NightCompletedEvent extends Event {
    private final ServerPlayer player;
    private final NightResult night;

    public NightCompletedEvent(ServerPlayer player, NightResult night) {
        this.player = player;
        this.night = night;
    }

    public ServerPlayer getPlayer() { return player; }
    public NightResult getNight() { return night; }
}

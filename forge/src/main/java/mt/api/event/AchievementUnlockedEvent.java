package mt.api.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.Event;

@SuppressWarnings("unused")
public class AchievementUnlockedEvent extends Event {
    private final ServerPlayer player;
    private final String id;

    public AchievementUnlockedEvent(ServerPlayer player, String id) {
        this.player = player;
        this.id = id;
    }

    public ServerPlayer getPlayer() { return player; }
    public String getId() { return id; }
}

package mt.integration.kubejs.event;

import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.server.level.ServerPlayer;

@SuppressWarnings("unused")
public class AchievementUnlockedKubeEvent implements KubeEvent {
    private final ServerPlayer player;
    private final String id;

    public AchievementUnlockedKubeEvent(ServerPlayer player, String id) {
        this.player = player;
        this.id = id;
    }

    public ServerPlayer getPlayer() { return player; }
    public String getId() { return id; }
}

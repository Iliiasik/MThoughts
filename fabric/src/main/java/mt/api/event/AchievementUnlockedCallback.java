package mt.api.event;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.level.ServerPlayer;

@FunctionalInterface
public interface AchievementUnlockedCallback {

    Event<AchievementUnlockedCallback> EVENT = EventFactory.createArrayBacked(
            AchievementUnlockedCallback.class,
            listeners -> (player, id) -> {
                for (AchievementUnlockedCallback listener : listeners) {
                    listener.onAchievementUnlocked(player, id);
                }
            });

    void onAchievementUnlocked(ServerPlayer player, String id);
}

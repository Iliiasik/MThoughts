package mt.api.event;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.level.ServerPlayer;

@FunctionalInterface
public interface SleepBlockedCallback {

    Event<SleepBlockedCallback> EVENT = EventFactory.createArrayBacked(
            SleepBlockedCallback.class,
            listeners -> (player, comfortLevel, blocked) -> {
                boolean result = blocked;
                for (SleepBlockedCallback listener : listeners) {
                    result = listener.onSleepBlocked(player, comfortLevel, result);
                }
                return result;
            });

    boolean onSleepBlocked(ServerPlayer player, int comfortLevel, boolean blocked);
}

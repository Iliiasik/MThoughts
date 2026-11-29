package mt.api.event;

import mt.common.NightResult;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.level.ServerPlayer;

@FunctionalInterface
public interface NightCompletedCallback {

    Event<NightCompletedCallback> EVENT = EventFactory.createArrayBacked(
            NightCompletedCallback.class,
            listeners -> (player, result) -> {
                for (NightCompletedCallback listener : listeners) {
                    listener.onNightCompleted(player, result);
                }
            });

    void onNightCompleted(ServerPlayer player, NightResult result);
}

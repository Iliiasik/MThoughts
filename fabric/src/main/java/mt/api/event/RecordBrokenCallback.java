package mt.api.event;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.server.level.ServerPlayer;

@FunctionalInterface
public interface RecordBrokenCallback {

    Event<RecordBrokenCallback> EVENT = EventFactory.createArrayBacked(
            RecordBrokenCallback.class,
            listeners -> (player, stat, value) -> {
                for (RecordBrokenCallback listener : listeners) {
                    listener.onRecordBroken(player, stat, value);
                }
            });

    void onRecordBroken(ServerPlayer player, String stat, int value);
}

package mt.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class SnapshotThrottle {
    private final long gap;
    private final Map<UUID, Long> sent = new HashMap<>();
    private final Set<UUID> waiting = new HashSet<>();

    SnapshotThrottle(long gap) {
        this.gap = gap;
    }

    boolean request(UUID player, long now) {
        Long last = sent.get(player);
        if (last != null && now - last < gap) {
            waiting.add(player);
            return false;
        }
        sent.put(player, now);
        waiting.remove(player);
        return true;
    }

    List<UUID> due(long now) {
        List<UUID> ready = new ArrayList<>();
        Iterator<UUID> players = waiting.iterator();
        while (players.hasNext()) {
            UUID player = players.next();
            if (now - sent.get(player) < gap) continue;
            players.remove();
            sent.put(player, now);
            ready.add(player);
        }
        return ready;
    }

    void forget(UUID player) {
        sent.remove(player);
        waiting.remove(player);
    }
}

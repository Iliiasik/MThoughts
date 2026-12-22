package mt.client.render;

import mt.client.manager.SleepStateManager;

final class SleepPresence {
    static final long DEBOUNCE_MS = 200;

    enum Change { NONE, STARTED, ENDED }

    private boolean visible;
    private float presence;
    private long updatedAt;
    private long lastSleepEnd;

    void fade(long now, SleepStateManager.Phase phase, int fadeInMs, int fadeOutMs) {
        long elapsed = Math.max(0L, now - updatedAt);
        updatedAt = now;
        if (visible && phase.sleeping()) {
            presence = Math.min(1f, presence + elapsed / (float) Math.max(1, fadeInMs));
        } else {
            presence = Math.max(0f, presence - elapsed / (float) Math.max(1, fadeOutMs));
        }
    }

    Change track(long now, SleepStateManager.Phase phase) {
        if (phase == SleepStateManager.Phase.WOKE_UP) lastSleepEnd = now;
        boolean settled = now - lastSleepEnd >= DEBOUNCE_MS;
        if (phase == SleepStateManager.Phase.FELL_ASLEEP && !visible && settled) {
            visible = true;
            updatedAt = now;
            return Change.STARTED;
        }
        if (!phase.sleeping() && visible && settled && presence <= 0f) {
            visible = false;
            return Change.ENDED;
        }
        return Change.NONE;
    }

    void reset() {
        visible = false;
        presence = 0f;
    }

    boolean visible() {
        return visible;
    }

    float presence() {
        return presence;
    }

    boolean showing() {
        return visible && presence > 0f;
    }
}

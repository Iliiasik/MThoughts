package mt.client.manager;

import net.minecraft.client.player.LocalPlayer;

public class SleepStateManager {
    private boolean isSleeping = false;
    private boolean wasSleeping = false;

    public void tick(LocalPlayer player) {
        wasSleeping = isSleeping;
        isSleeping = player != null && player.isSleeping();
    }

    public enum Phase {
        AWAKE, FELL_ASLEEP, ASLEEP, WOKE_UP;

        public boolean sleeping() {
            return this == FELL_ASLEEP || this == ASLEEP;
        }
    }

    public Phase phase() {
        if (isSleeping) return wasSleeping ? Phase.ASLEEP : Phase.FELL_ASLEEP;
        return wasSleeping ? Phase.WOKE_UP : Phase.AWAKE;
    }
}


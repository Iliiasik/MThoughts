package mt.integration.kubejs.event;

import dev.latvian.mods.kubejs.event.KubeEvent;
import mt.common.NightResult;
import net.minecraft.server.level.ServerPlayer;

@SuppressWarnings("unused")
public class NightCompletedKubeEvent implements KubeEvent {
    private final ServerPlayer player;
    private final NightResult night;

    public NightCompletedKubeEvent(ServerPlayer player, NightResult night) {
        this.player = player;
        this.night = night;
    }

    public ServerPlayer getPlayer() { return player; }
    public int getBlocksDestroyed() { return night.blocksDestroyed(); }
    public int getDistanceWalked() { return night.distanceWalked(); }
    public int getMobsKilled() { return night.mobsKilled(); }
    public int getDeaths() { return night.deaths(); }
    public int getJumps() { return night.jumps(); }
    public int getDamageDealt() { return night.damageDealt(); }
    public int getComfort() { return night.comfort(); }
    public int getWellRestedLevel() { return night.wellRestedLevel(); }
    public boolean isMvp() { return night.mvp(); }
    public boolean isNightmare() { return night.nightmare(); }
    public int getExperience() { return night.experience(); }
}

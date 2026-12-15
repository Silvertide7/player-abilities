package net.silvertide.player_abilities.api.aura.event;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.silvertide.player_abilities.api.aura.Aura;

public class AuraStartEvent extends PlayerEvent implements ICancellableEvent {
    private final Aura aura;
    private final boolean isRefresh;
    private int durationTicks;
    private int level;

    public AuraStartEvent(ServerPlayer owner, Aura aura, boolean isRefresh, int durationTicks, int level) {
        super(owner);
        this.aura = aura;
        this.isRefresh = isRefresh;
        this.durationTicks = durationTicks;
        this.level = level;
    }

    public Aura getAura() {
        return aura;
    }

    public boolean isRefresh() {
        return isRefresh;
    }

    public int getDurationTicks() {
        return durationTicks;
    }

    public void setDurationTicks(int durationTicks) {
        this.durationTicks = durationTicks;
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        this.level = level;
    }
}

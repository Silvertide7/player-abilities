package net.silvertide.player_abilities.api.aura.event;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.silvertide.player_abilities.api.aura.Aura;

public class AuraStartEvent extends PlayerEvent implements ICancellableEvent {
    private final Aura aura;

    public AuraStartEvent(ServerPlayer owner, Aura aura) {
        super(owner);
        this.aura = aura;
    }

    public Aura getAura() {
        return aura;
    }
}

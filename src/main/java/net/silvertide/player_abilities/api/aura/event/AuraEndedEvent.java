package net.silvertide.player_abilities.api.aura.event;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.silvertide.player_abilities.api.aura.AuraEndReason;
import net.silvertide.player_abilities.api.aura.AuraInstance;

public class AuraEndedEvent extends PlayerEvent {
    private final AuraInstance instance;
    private final AuraEndReason reason;

    public AuraEndedEvent(ServerPlayer owner, AuraInstance instance, AuraEndReason reason) {
        super(owner);
        this.instance = instance;
        this.reason = reason;
    }

    public AuraInstance getInstance() {
        return instance;
    }

    public AuraEndReason getReason() {
        return reason;
    }
}

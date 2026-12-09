package net.silvertide.player_abilities.api.shield.event;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.silvertide.player_abilities.api.shield.ShieldEndReason;
import net.silvertide.player_abilities.api.shield.ShieldInstance;

public class ShieldEndedEvent extends LivingEvent {
    private final ShieldInstance instance;
    private final ShieldEndReason reason;

    public ShieldEndedEvent(LivingEntity target, ShieldInstance instance, ShieldEndReason reason) {
        super(target);
        this.instance = instance;
        this.reason = reason;
    }

    public ShieldInstance getInstance() {
        return instance;
    }

    public ShieldEndReason getReason() {
        return reason;
    }
}

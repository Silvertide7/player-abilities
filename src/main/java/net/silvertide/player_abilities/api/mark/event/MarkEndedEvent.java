package net.silvertide.player_abilities.api.mark.event;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.silvertide.player_abilities.api.mark.MarkEndReason;
import net.silvertide.player_abilities.api.mark.MarkInstance;

public class MarkEndedEvent extends LivingEvent {
    private final MarkInstance instance;
    private final MarkEndReason reason;

    public MarkEndedEvent(LivingEntity target, MarkInstance instance, MarkEndReason reason) {
        super(target);
        this.instance = instance;
        this.reason = reason;
    }

    public MarkInstance getInstance() {
        return instance;
    }

    public MarkEndReason getReason() {
        return reason;
    }
}

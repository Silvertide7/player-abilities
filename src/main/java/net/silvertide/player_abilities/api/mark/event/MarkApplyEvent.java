package net.silvertide.player_abilities.api.mark.event;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.silvertide.player_abilities.api.mark.Mark;
import org.jetbrains.annotations.Nullable;

public class MarkApplyEvent extends LivingEvent implements ICancellableEvent {
    private final Mark mark;
    @Nullable
    private final LivingEntity applier;

    public MarkApplyEvent(LivingEntity target, Mark mark, @Nullable LivingEntity applier) {
        super(target);
        this.mark = mark;
        this.applier = applier;
    }

    public Mark getMark() {
        return mark;
    }

    @Nullable
    public LivingEntity getApplier() {
        return applier;
    }
}

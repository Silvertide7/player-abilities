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
    private final boolean isRefresh;
    private int durationTicks;
    private int level;

    public MarkApplyEvent(LivingEntity target, Mark mark, @Nullable LivingEntity applier, boolean isRefresh,
                          int durationTicks, int level) {
        super(target);
        this.mark = mark;
        this.applier = applier;
        this.isRefresh = isRefresh;
        this.durationTicks = durationTicks;
        this.level = level;
    }

    public Mark getMark() {
        return mark;
    }

    @Nullable
    public LivingEntity getApplier() {
        return applier;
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

package net.silvertide.player_abilities.dev;

import net.minecraft.world.entity.LivingEntity;
import net.silvertide.player_abilities.api.mark.Mark;
import net.silvertide.player_abilities.api.mark.MarkEndReason;
import net.silvertide.player_abilities.api.mark.MarkInstance;
import net.silvertide.player_abilities.api.mark.MarkScope;
import net.silvertide.player_abilities.api.mark.MarkVisibility;

public final class ExposedMark extends Mark {
    private static final float DAMAGE_WHEN_CONSUMED = 10f;
    private static final int STACK_DECAY_INTERVAL_TICKS = 40;

    @Override
    public int getColorRgb() {
        return 0xFFD23F;
    }

    @Override
    public MarkVisibility getOutlineVisibility() {
        return MarkVisibility.EVERYONE;
    }

    @Override
    public MarkScope getScope() {
        return MarkScope.SHARED;
    }

    @Override
    public int getMaxStacks() {
        return 3;
    }

    @Override
    public boolean isConsumedAtMaxStacks() {
        return true;
    }

    @Override
    public int getStackDecayIntervalTicks() {
        return STACK_DECAY_INTERVAL_TICKS;
    }

    @Override
    public boolean showsStacks() {
        return true;
    }

    @Override
    public void onEnded(LivingEntity target, MarkInstance instance, MarkEndReason reason) {
        if (reason == MarkEndReason.CONSUMED) {
            target.invulnerableTime = 0;
            target.hurt(target.damageSources().magic(), DAMAGE_WHEN_CONSUMED);
        }
    }
}

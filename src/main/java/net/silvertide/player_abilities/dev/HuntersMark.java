package net.silvertide.player_abilities.dev;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.silvertide.player_abilities.api.mark.Mark;
import net.silvertide.player_abilities.api.mark.MarkInstance;
import net.silvertide.player_abilities.api.mark.MarkVisibility;

public final class HuntersMark extends Mark {
    private static final float DAMAGE_MULTIPLIER_FROM_APPLIER = 1.1f;

    @Override
    public int getColorRgb() {
        return 0xFF5A1F;
    }

    @Override
    public MarkVisibility getOutlineVisibility() {
        return MarkVisibility.APPLIER_ONLY;
    }

    @Override
    public MarkVisibility getParticleVisibility() {
        return MarkVisibility.EVERYONE;
    }

    @Override
    public int getMaxTargetsPerApplier() {
        return 1;
    }

    @Override
    public void onTick(LivingEntity target, MarkInstance instance) {
        target.removeEffect(MobEffects.INVISIBILITY);
    }

    @Override
    public float modifyIncomingDamage(LivingEntity target, MarkInstance instance, DamageSource damageSource, float amount) {
        return instance.isAppliedBy(damageSource.getEntity()) ? amount * DAMAGE_MULTIPLIER_FROM_APPLIER : amount;
    }
}

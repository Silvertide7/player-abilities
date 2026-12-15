package net.silvertide.player_abilities.dev;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.silvertide.player_abilities.api.mark.Mark;
import net.silvertide.player_abilities.api.mark.MarkEndReason;
import net.silvertide.player_abilities.api.mark.MarkInstance;

public final class ThrowingMark extends Mark {
    @Override
    public void onApplied(LivingEntity target, MarkInstance instance) {
        throw new IllegalStateException("onApplied failed on purpose");
    }

    @Override
    public void onTick(LivingEntity target, MarkInstance instance) {
        throw new IllegalStateException("onTick failed on purpose");
    }

    @Override
    public float modifyIncomingDamage(LivingEntity target, MarkInstance instance, DamageSource damageSource, float amount) {
        throw new IllegalStateException("modifyIncomingDamage failed on purpose");
    }

    @Override
    public void onDamageTaken(LivingEntity target, MarkInstance instance, DamageSource damageSource, float amount) {
        throw new IllegalStateException("onDamageTaken failed on purpose");
    }

    @Override
    public void onEnded(LivingEntity target, MarkInstance instance, MarkEndReason reason) {
        throw new IllegalStateException("onEnded failed on purpose");
    }
}

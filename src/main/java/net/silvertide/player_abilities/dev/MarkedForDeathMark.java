package net.silvertide.player_abilities.dev;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.silvertide.player_abilities.api.mark.Mark;
import net.silvertide.player_abilities.api.mark.MarkAPI;
import net.silvertide.player_abilities.api.mark.MarkEndReason;
import net.silvertide.player_abilities.api.mark.MarkInstance;
import net.silvertide.player_abilities.api.mark.MarkVisibility;

public final class MarkedForDeathMark extends Mark {
    private static final float STORED_DAMAGE_FRACTION_DEALT_ON_EXPIRY = 0.3f;
    private static final double SPREAD_RADIUS_BLOCKS = 6.0;

    @Override
    public int getColorRgb() {
        return 0x9B30FF;
    }

    @Override
    public MarkVisibility getParticleVisibility() {
        return MarkVisibility.EVERYONE;
    }

    @Override
    public void onApplied(LivingEntity target, MarkInstance instance) {
        instance.setData(0f);
    }

    @Override
    public void onDamageTaken(LivingEntity target, MarkInstance instance, DamageSource damageSource, float amount) {
        instance.setData(storedDamage(instance) + amount);
    }

    @Override
    public void onDeath(LivingEntity target, MarkInstance instance, DamageSource damageSource) {
        if (!(target.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        LivingEntity applier = instance.getApplier(serverLevel);
        for (Monster nearbyMonster : serverLevel.getEntitiesOfClass(Monster.class,
                target.getBoundingBox().inflate(SPREAD_RADIUS_BLOCKS), monster -> monster != target)) {
            MarkAPI.apply(nearbyMonster, this, applier, instance.getTotalTicks(), instance.getLevel());
        }
    }

    @Override
    public void onEnded(LivingEntity target, MarkInstance instance, MarkEndReason reason) {
        float burstDamage = storedDamage(instance) * STORED_DAMAGE_FRACTION_DEALT_ON_EXPIRY;
        if (reason == MarkEndReason.EXPIRED && burstDamage > 0) {
            target.invulnerableTime = 0;
            target.hurt(target.damageSources().magic(), burstDamage);
        }
    }

    private static float storedDamage(MarkInstance instance) {
        return instance.getData() instanceof Float storedDamage ? storedDamage : 0f;
    }
}

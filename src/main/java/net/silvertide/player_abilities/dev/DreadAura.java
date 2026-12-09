package net.silvertide.player_abilities.dev;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.silvertide.player_abilities.api.EffectGrant;
import net.silvertide.player_abilities.api.aura.Aura;
import net.silvertide.player_abilities.api.aura.AuraInstance;
import net.silvertide.player_abilities.api.aura.AuraTargets;
import net.silvertide.player_abilities.api.aura.AuraVisibility;

import java.util.List;

public final class DreadAura extends Aura {
    private static final double RADIUS_BLOCKS = 6;
    private static final int SLOWNESS_LINGER_TICKS = 40;
    private static final float DAMAGE_PER_PULSE = 1f;

    @Override
    public double getRadius(int level) {
        return RADIUS_BLOCKS;
    }

    @Override
    public AuraTargets getTargets() {
        return AuraTargets.HOSTILE;
    }

    @Override
    public List<EffectGrant> getEffectGrants(int level) {
        return List.of(new EffectGrant(MobEffects.MOVEMENT_SLOWDOWN, SLOWNESS_LINGER_TICKS, 1));
    }

    @Override
    public int getColorRgb() {
        return 0x9B30FF;
    }

    @Override
    public AuraVisibility getRingVisibility() {
        return AuraVisibility.OWNER_ONLY;
    }

    @Override
    public void onPulse(ServerPlayer owner, AuraInstance instance, List<LivingEntity> entitiesInRange) {
        for (LivingEntity entityInRange : entitiesInRange) {
            entityInRange.hurt(owner.damageSources().indirectMagic(owner, owner), DAMAGE_PER_PULSE);
        }
    }
}

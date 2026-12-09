package net.silvertide.player_abilities.dev;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.silvertide.player_abilities.api.aura.Aura;
import net.silvertide.player_abilities.api.aura.AuraEndReason;
import net.silvertide.player_abilities.api.aura.AuraInstance;

import java.util.List;

public final class ThrowingAura extends Aura {
    private static final double RADIUS_BLOCKS = 3;

    @Override
    public double getRadius(int level) {
        return RADIUS_BLOCKS;
    }

    @Override
    public void onEntityEntered(ServerPlayer owner, AuraInstance instance, LivingEntity entity) {
        throw new IllegalStateException("onEntityEntered failed on purpose");
    }

    @Override
    public void onEntityLeft(ServerPlayer owner, AuraInstance instance, LivingEntity entity) {
        throw new IllegalStateException("onEntityLeft failed on purpose");
    }

    @Override
    public void onPulse(ServerPlayer owner, AuraInstance instance, List<LivingEntity> entitiesInRange) {
        throw new IllegalStateException("onPulse failed on purpose");
    }

    @Override
    public void onEnded(ServerPlayer owner, AuraInstance instance, AuraEndReason reason) {
        throw new IllegalStateException("onEnded failed on purpose");
    }
}

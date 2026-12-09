package net.silvertide.player_abilities.dev;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.silvertide.player_abilities.api.aura.Aura;
import net.silvertide.player_abilities.api.aura.AuraAPI;
import net.silvertide.player_abilities.api.aura.AuraInstance;

import java.util.ArrayList;
import java.util.List;

public final class EnterLeaveRecordingAura extends Aura {
    public record EnterLeaveLog(List<LivingEntity> entered, List<LivingEntity> left) {
    }

    private static final double RADIUS_BLOCKS = 3;

    private final boolean stopsItselfWhenAnEntityEnters;

    public EnterLeaveRecordingAura(boolean stopsItselfWhenAnEntityEnters) {
        this.stopsItselfWhenAnEntityEnters = stopsItselfWhenAnEntityEnters;
    }

    static EnterLeaveLog logOf(AuraInstance instance) {
        return (EnterLeaveLog) instance.getData();
    }

    @Override
    public double getRadius(int level) {
        return RADIUS_BLOCKS;
    }

    @Override
    public void onStarted(ServerPlayer owner, AuraInstance instance) {
        instance.setData(new EnterLeaveLog(new ArrayList<>(), new ArrayList<>()));
    }

    @Override
    public void onEntityEntered(ServerPlayer owner, AuraInstance instance, LivingEntity entity) {
        logOf(instance).entered().add(entity);
        if (stopsItselfWhenAnEntityEnters) {
            AuraAPI.stop(owner, this);
        }
    }

    @Override
    public void onEntityLeft(ServerPlayer owner, AuraInstance instance, LivingEntity entity) {
        logOf(instance).left().add(entity);
    }
}

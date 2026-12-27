package net.silvertide.player_abilities.api;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public abstract class ActiveAbility extends GatedAbility {
    public static final double DEFAULT_USE_DRIFT_ALLOWANCE_BLOCKS = 0.5;

    public abstract AbilityUseType getUseType();

    public int getUseTicks(int level) {
        return 0;
    }

    public boolean canUse(ServerPlayer player, int level) {
        return true;
    }

    public void onUse(ServerPlayer player, int level) {
    }

    public void onUseStart(ServerPlayer player, int level) {
    }

    public void onUseTick(ServerPlayer player, int level, int elapsedTicks, int totalTicks) {
    }

    public void onUseComplete(ServerPlayer player, int level, boolean cancelled) {
    }

    public void onUseReleased(ServerPlayer player, int level) {
    }

    public boolean isInterruptedByDamage() {
        return true;
    }

    public boolean requiresStationary() {
        return false;
    }

    public boolean requiresOnGround() {
        return false;
    }

    public double getUseDriftAllowanceBlocks(int level) {
        return DEFAULT_USE_DRIFT_ALLOWANCE_BLOCKS;
    }

    public UseMovement getUseMovement(int level) {
        return UseMovement.NORMAL;
    }

    public boolean canBeCountered() {
        return true;
    }

    public Optional<ResourceLocation> getUseAnimation(int level) {
        return Optional.empty();
    }

    @Nullable
    public Component getUseFailureMessage(ServerPlayer player, int level) {
        return null;
    }
}

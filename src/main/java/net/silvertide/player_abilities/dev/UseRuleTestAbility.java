package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityUseType;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.api.UseMovement;

public final class UseRuleTestAbility extends ActiveAbility {
    public static final int USE_TICKS = 100;
    private final UseMovement movement;
    private final double driftAllowanceBlocks;
    private final boolean requiresOnGround;

    public UseRuleTestAbility(UseMovement movement, double driftAllowanceBlocks, boolean requiresOnGround) {
        this.movement = movement;
        this.driftAllowanceBlocks = driftAllowanceBlocks;
        this.requiresOnGround = requiresOnGround;
    }

    @Override
    public AbilityUseType getUseType() {
        return AbilityUseType.CHANNELED;
    }

    @Override
    public int getUseTicks(int level) {
        return USE_TICKS;
    }

    @Override
    public int getCooldownTicks(int level) {
        return 0;
    }

    @Override
    public boolean requiresStationary() {
        return true;
    }

    @Override
    public boolean requiresOnGround() {
        return requiresOnGround;
    }

    @Override
    public double getUseDriftAllowanceBlocks(int level) {
        return driftAllowanceBlocks;
    }

    @Override
    public UseMovement getUseMovement(int level) {
        return movement;
    }

    @Override
    public ResourceLocation getCategory() {
        return PlayerAbilities.id("restoration");
    }
}

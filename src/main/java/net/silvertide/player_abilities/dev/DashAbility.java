package net.silvertide.player_abilities.dev;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.silvertide.player_abilities.api.AbilityUseType;
import net.silvertide.player_abilities.api.ActiveAbility;

public final class DashAbility extends ActiveAbility {
    static final int MAX_CHARGES = 3;
    static final int RECHARGE_TICKS = 100;
    private static final double DASH_SPEED = 1.4;

    @Override
    public AbilityUseType getUseType() {
        return AbilityUseType.INSTANT;
    }

    @Override
    public int getCooldownTicks(int level) {
        return RECHARGE_TICKS;
    }

    @Override
    public int getMaxCharges(int level) {
        return MAX_CHARGES;
    }

    @Override
    public void onUse(ServerPlayer player, int level) {
        Vec3 horizontalLook = player.getLookAngle().multiply(1, 0, 1).normalize();
        player.setDeltaMovement(horizontalLook.scale(DASH_SPEED).add(0, player.getDeltaMovement().y, 0));
        player.hurtMarked = true;
    }
}

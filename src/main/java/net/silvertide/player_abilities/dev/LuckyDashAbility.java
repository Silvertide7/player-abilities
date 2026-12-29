package net.silvertide.player_abilities.dev;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityResource;
import net.silvertide.player_abilities.api.AbilityResourceColors;
import net.silvertide.player_abilities.api.AbilityUseType;
import net.silvertide.player_abilities.api.ActiveAbility;

import java.util.Optional;

public final class LuckyDashAbility extends ActiveAbility {
    static final int MAX_CHARGES = 2;
    static final int RECHARGE_TICKS = 100;
    static final int EFFECT_DURATION_TICKS = 60;
    static final int RESOURCE_HOLD_TICKS = 60;
    static final int RESOURCE_MAX_VALUE = 5;
    static final int LUCKY_MAX_VALUE_EXTENSION = 3;
    static final int LUCKY_COOLDOWN_REDUCTION_TICKS = 40;
    static final int LUCKY_EFFECT_EXTENSION_TICKS = 40;
    static final int LUCKY_HOLD_EXTENSION_TICKS = 40;
    static int maxChargesAdjustCallCount;
    private static final AbilityResource LUCK_POOL = new AbilityResource(RESOURCE_MAX_VALUE, RESOURCE_HOLD_TICKS, 10,
            new AbilityResourceColors(0xFF123A1A, 0xFF30C050, 0xFF90FFA0));

    @Override
    public AbilityUseType getUseType() {
        return AbilityUseType.INSTANT;
    }

    @Override
    public int getCooldownTicks(int level) {
        return RECHARGE_TICKS;
    }

    @Override
    public int adjustCooldownTicks(ServerPlayer player, int level, int resolvedTicks) {
        return isLucky(player) ? resolvedTicks - LUCKY_COOLDOWN_REDUCTION_TICKS : resolvedTicks;
    }

    @Override
    public int getMaxCharges(int level) {
        return MAX_CHARGES;
    }

    @Override
    public int adjustMaxCharges(ServerPlayer player, int level, int resolvedCharges) {
        maxChargesAdjustCallCount++;
        return isLucky(player) ? resolvedCharges + 1 : resolvedCharges;
    }

    @Override
    public int getEffectDurationTicks(int level) {
        return EFFECT_DURATION_TICKS;
    }

    @Override
    public int adjustEffectDurationTicks(ServerPlayer player, int level, int resolvedTicks) {
        return isLucky(player) ? resolvedTicks + LUCKY_EFFECT_EXTENSION_TICKS : resolvedTicks;
    }

    @Override
    public Optional<AbilityResource> getResource(int level) {
        return Optional.of(LUCK_POOL);
    }

    @Override
    public int adjustResourceMaxValue(ServerPlayer player, int level, int resolvedMaxValue) {
        return isLucky(player) ? resolvedMaxValue + LUCKY_MAX_VALUE_EXTENSION : resolvedMaxValue;
    }

    @Override
    public int adjustResourceHoldTicks(ServerPlayer player, int level, int resolvedTicks) {
        return isLucky(player) ? resolvedTicks + LUCKY_HOLD_EXTENSION_TICKS : resolvedTicks;
    }

    @Override
    public void onUse(ServerPlayer player, int level) {
        AbilityAPI.addResourceValue(player, this, 1);
    }

    private static boolean isLucky(ServerPlayer player) {
        return player.getAttributeValue(Attributes.LUCK) > 0;
    }
}

package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityResourceAmount;
import net.silvertide.player_abilities.api.AbilityResourceCost;
import net.silvertide.player_abilities.api.AbilityUseType;
import net.silvertide.player_abilities.api.ActiveAbility;

public final class SoulMendAbility extends ActiveAbility {
    public static final int MANA_COST = 20;
    public static final int SOUL_SHARDS_TO_EMPOWER = 3;
    public static final float HEALTH_MENDED = 2.0f;
    public static final float HEALTH_MENDED_WHEN_EMPOWERED = 6.0f;
    private static final int COOLDOWN_TICKS = 20;
    private static final ResourceLocation MEND_ANIMATION =
            ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "instant_self");

    private final AbilityResourceCost empoweringCost;

    public SoulMendAbility(Ability soulShards) {
        AbilityResourceAmount shards = AbilityResourceAmount.flat(SOUL_SHARDS_TO_EMPOWER);
        this.empoweringCost = new AbilityResourceCost(soulShards, shards, shards);
    }

    @Override
    public AbilityUseType getUseType() {
        return AbilityUseType.INSTANT;
    }

    @Override
    public int getCooldownTicks(int level) {
        return COOLDOWN_TICKS;
    }

    @Override
    public int getManaCost(int level) {
        return MANA_COST;
    }

    @Override
    public void onUse(ServerPlayer player, int level) {
        AbilityAPI.playAnimation(player, MEND_ANIMATION);
        boolean isEmpowered = AbilityAPI.meetsResourceCost(player, empoweringCost);
        if (isEmpowered) {
            AbilityAPI.payResourceCost(player, empoweringCost);
        }
        player.heal(isEmpowered ? HEALTH_MENDED_WHEN_EMPOWERED : HEALTH_MENDED);
    }
}

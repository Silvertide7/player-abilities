package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityResourceAmount;
import net.silvertide.player_abilities.api.AbilityResourceCost;
import net.silvertide.player_abilities.api.AbilityUseType;
import net.silvertide.player_abilities.api.ActiveAbility;

import java.util.Optional;

public final class SoulBurstAbility extends ActiveAbility {
    public static final int MANA_COST = 30;
    public static final int SOUL_SHARDS_COST = 2;
    public static final int CHARGE_TICKS = 100;
    private static final int COOLDOWN_TICKS = 60;
    private static final double BURST_RADIUS_BLOCKS = 4.0;
    private static final float BURST_DAMAGE = 6.0f;
    public static final ResourceLocation CHARGE_ANIMATION =
            ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "charge_raised_hand");
    private static final ResourceLocation RELEASE_ANIMATION =
            ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "long_cast_finish");

    private final AbilityResourceCost soulShardCost;

    public SoulBurstAbility(Ability soulShards) {
        AbilityResourceAmount shards = AbilityResourceAmount.flat(SOUL_SHARDS_COST);
        this.soulShardCost = new AbilityResourceCost(soulShards, shards, shards);
    }

    @Override
    public AbilityUseType getUseType() {
        return AbilityUseType.CHARGED;
    }

    @Override
    public int getUseTicks(int level) {
        return CHARGE_TICKS;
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
    public Optional<AbilityResourceCost> getResourceCost(int level) {
        return Optional.of(soulShardCost);
    }

    @Override
    public Optional<ResourceLocation> getUseAnimation(int level) {
        return Optional.of(CHARGE_ANIMATION);
    }

    @Override
    public void onUseReleased(ServerPlayer player, int level) {
        AbilityAPI.playAnimation(player, RELEASE_ANIMATION);
        player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(BURST_RADIUS_BLOCKS),
                        nearby -> nearby != player)
                .forEach(nearby -> nearby.hurt(player.damageSources().playerAttack(player), BURST_DAMAGE));
    }
}

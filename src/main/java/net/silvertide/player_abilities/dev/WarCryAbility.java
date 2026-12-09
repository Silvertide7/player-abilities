package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.silvertide.player_abilities.api.AbilityUseType;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.api.aura.Aura;
import net.silvertide.player_abilities.api.aura.AuraAPI;

import java.util.Optional;

public final class WarCryAbility extends ActiveAbility {
    static final int EFFECT_DURATION_TICKS = 200;
    private static final int COOLDOWN_TICKS = 40;

    private final Aura aura;

    WarCryAbility(Aura aura) {
        this.aura = aura;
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
    public int getEffectDurationTicks(int level) {
        return EFFECT_DURATION_TICKS;
    }

    @Override
    public Optional<ResourceLocation> getExclusiveGroup() {
        return Optional.of(StancePassiveAbility.STANCE_GROUP);
    }

    @Override
    public void onEffectStart(ServerPlayer player, int level) {
        AuraAPI.start(player, aura, AuraAPI.INFINITE_DURATION, level);
    }

    @Override
    public void onEffectEnd(ServerPlayer player, int level, boolean expired) {
        AuraAPI.stop(player, aura);
    }
}

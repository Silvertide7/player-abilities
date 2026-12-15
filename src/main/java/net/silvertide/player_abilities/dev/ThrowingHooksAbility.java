package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityUseType;
import net.silvertide.player_abilities.api.ActiveAbility;

public final class ThrowingHooksAbility extends ActiveAbility {
    public static final int USE_TICKS = 2;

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
    public void onUseStart(ServerPlayer player, int level) {
        throw new IllegalStateException("onUseStart failed on purpose");
    }

    @Override
    public void onUseTick(ServerPlayer player, int level, int elapsedTicks, int totalTicks) {
        throw new IllegalStateException("onUseTick failed on purpose");
    }

    @Override
    public void onUseComplete(ServerPlayer player, int level, boolean cancelled) {
        throw new IllegalStateException("onUseComplete failed on purpose");
    }

    @Override
    public void onUseReleased(ServerPlayer player, int level) {
        throw new IllegalStateException("onUseReleased failed on purpose");
    }

    @Override
    public ResourceLocation getCategory() {
        return PlayerAbilities.id("restoration");
    }
}

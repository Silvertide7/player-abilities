package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.silvertide.player_abilities.api.PassiveAbility;
import net.silvertide.player_abilities.api.aura.Aura;
import net.silvertide.player_abilities.api.aura.AuraAPI;

import java.util.Optional;

public final class StancePassiveAbility extends PassiveAbility {
    static final ResourceLocation STANCE_GROUP = ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "stances");

    private final Aura aura;
    private final boolean playerToggleable;

    StancePassiveAbility(Aura aura, boolean playerToggleable) {
        this.aura = aura;
        this.playerToggleable = playerToggleable;
    }

    @Override
    public boolean isPlayerToggleable() {
        return playerToggleable;
    }

    @Override
    public Optional<ResourceLocation> getExclusiveGroup() {
        return Optional.of(STANCE_GROUP);
    }

    @Override
    public void onActivated(ServerPlayer player, int level) {
        AuraAPI.start(player, aura, AuraAPI.INFINITE_DURATION, level);
    }

    @Override
    public void onDeactivated(ServerPlayer player, int level) {
        AuraAPI.stop(player, aura);
    }
}

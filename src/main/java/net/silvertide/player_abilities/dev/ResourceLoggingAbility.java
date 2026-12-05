package net.silvertide.player_abilities.dev;

import net.minecraft.server.level.ServerPlayer;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityResource;
import net.silvertide.player_abilities.api.PassiveAbility;

import java.util.Optional;

public final class ResourceLoggingAbility extends PassiveAbility {
    private final AbilityResource resource;

    public ResourceLoggingAbility(AbilityResource resource) {
        this.resource = resource;
    }

    @Override
    public Optional<AbilityResource> getResource(int level) {
        return Optional.of(resource);
    }

    @Override
    public void onResourceChanged(ServerPlayer player, int level, int oldValue, int newValue) {
        PlayerAbilities.LOGGER.info("{} resource for {} at level {}: {} -> {}",
                getId(), player.getName().getString(), level, oldValue, newValue);
    }
}

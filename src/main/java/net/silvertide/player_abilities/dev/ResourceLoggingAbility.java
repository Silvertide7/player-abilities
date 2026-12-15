package net.silvertide.player_abilities.dev;

import net.minecraft.server.level.ServerPlayer;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityResource;
import net.silvertide.player_abilities.api.PassiveAbility;
import net.silvertide.player_abilities.api.ResourceAttributeGrant;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class ResourceLoggingAbility extends PassiveAbility {
    public record ResourceChange(UUID playerId, int oldValue, int newValue) {
    }

    private final AbilityResource resource;
    private final List<ResourceAttributeGrant> resourceAttributeGrants;
    private ResourceChange lastChange;

    public ResourceLoggingAbility(AbilityResource resource) {
        this(resource, List.of());
    }

    public ResourceLoggingAbility(AbilityResource resource, List<ResourceAttributeGrant> resourceAttributeGrants) {
        this.resource = resource;
        this.resourceAttributeGrants = resourceAttributeGrants;
    }

    public ResourceChange getLastChange() {
        return lastChange;
    }

    @Override
    public Optional<AbilityResource> getResource(int level) {
        return Optional.of(resource);
    }

    @Override
    public List<ResourceAttributeGrant> getResourceAttributeGrants(int level) {
        return resourceAttributeGrants;
    }

    @Override
    public void onResourceChanged(ServerPlayer player, int level, int oldValue, int newValue) {
        lastChange = new ResourceChange(player.getUUID(), oldValue, newValue);
        PlayerAbilities.LOGGER.info("{} resource for {} at level {}: {} -> {}",
                getId(), player.getName().getString(), level, oldValue, newValue);
    }
}

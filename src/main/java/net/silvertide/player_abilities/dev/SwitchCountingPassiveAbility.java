package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.PassiveAbility;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class SwitchCountingPassiveAbility extends PassiveAbility {
    private static final ResourceLocation ABILITY_CAST_WHEN_SWITCHED_OFF =
            ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "survival_focus");

    private final Map<UUID, Integer> activationsByPlayer = new HashMap<>();
    private final Map<UUID, Integer> deactivationsByPlayer = new HashMap<>();

    @Override
    public boolean isDisabledInProtectedStructures() {
        return true;
    }

    @Override
    public void onActivated(ServerPlayer player, int level) {
        activationsByPlayer.merge(player.getUUID(), 1, Integer::sum);
    }

    @Override
    public void onDeactivated(ServerPlayer player, int level) {
        deactivationsByPlayer.merge(player.getUUID(), 1, Integer::sum);
        AbilityRegistry.getActive(ABILITY_CAST_WHEN_SWITCHED_OFF).ifPresent(castFromHook -> AbilityAPI.use(player, castFromHook));
    }

    public int activations(ServerPlayer player) {
        return activationsByPlayer.getOrDefault(player.getUUID(), 0);
    }

    public int deactivations(ServerPlayer player) {
        return deactivationsByPlayer.getOrDefault(player.getUUID(), 0);
    }
}

package net.silvertide.player_abilities.api.shield;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.NewRegistryEvent;
import net.neoforged.neoforge.registries.RegistryBuilder;
import net.silvertide.player_abilities.PlayerAbilities;

public final class ShieldRegistry {
    public static final ResourceKey<Registry<Shield>> SHIELD_REGISTRY_KEY =
            ResourceKey.createRegistryKey(PlayerAbilities.id("shields"));
    public static final Registry<Shield> SHIELDS = new RegistryBuilder<>(SHIELD_REGISTRY_KEY).create();

    private ShieldRegistry() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((NewRegistryEvent event) -> event.register(SHIELDS));
    }
}

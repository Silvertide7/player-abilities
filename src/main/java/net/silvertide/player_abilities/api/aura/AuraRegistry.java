package net.silvertide.player_abilities.api.aura;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.NewRegistryEvent;
import net.neoforged.neoforge.registries.RegistryBuilder;
import net.silvertide.player_abilities.PlayerAbilities;

public final class AuraRegistry {
    public static final ResourceKey<Registry<Aura>> AURA_REGISTRY_KEY =
            ResourceKey.createRegistryKey(PlayerAbilities.id("auras"));
    public static final Registry<Aura> AURAS = new RegistryBuilder<>(AURA_REGISTRY_KEY).create();

    private AuraRegistry() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((NewRegistryEvent event) -> event.register(AURAS));
    }
}

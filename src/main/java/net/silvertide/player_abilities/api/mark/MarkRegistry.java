package net.silvertide.player_abilities.api.mark;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.NewRegistryEvent;
import net.neoforged.neoforge.registries.RegistryBuilder;
import net.silvertide.player_abilities.PlayerAbilities;

public final class MarkRegistry {
    public static final ResourceKey<Registry<Mark>> MARK_REGISTRY_KEY =
            ResourceKey.createRegistryKey(PlayerAbilities.id("marks"));
    public static final Registry<Mark> MARKS = new RegistryBuilder<>(MARK_REGISTRY_KEY).create();

    private MarkRegistry() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((NewRegistryEvent event) -> event.register(MARKS));
    }
}

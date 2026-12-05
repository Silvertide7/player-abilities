package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.AbilityResource;
import net.silvertide.player_abilities.api.AbilityResourceColors;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID)
public final class DevAbilities {
    public static final String DEV_NAMESPACE = "player_abilities_dev";

    private DevAbilities() {
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        event.register(AbilityRegistry.ABILITY_REGISTRY_KEY, helper -> {
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "restful_meditation"),
                    new RestfulMeditationAbility());
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "swift_step"),
                    new SwiftStepAbility());
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "guardian_angel"),
                    new GuardianAngelAbility());
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "adrenaline"),
                    new AdrenalineAbility());
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "blood_price"),
                    new BloodPriceAbility());
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "last_stand"),
                    new LastStandAbility());
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "steady_hand"),
                    new SteadyHandAbility());
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "riposte"),
                    new RiposteAbility());
            ResourceLoggingAbility tempo = new ResourceLoggingAbility(new AbilityResource(10, 60, 10,
                    new AbilityResourceColors(0xFF3A2A12, 0xFFE0A030, 0xFFFFE070)));
            ResourceLoggingAbility fervor = new ResourceLoggingAbility(new AbilityResource(100, 40, 2,
                    new AbilityResourceColors(0xFF401818, 0xFFD04040, 0xFFFF9090)));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "tempo"), tempo);
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "fervor"), fervor);
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "tempo_leap"),
                    new TempoLeapAbility(tempo));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "fervor_release"),
                    new FervorReleaseAbility(fervor));
        });
    }
}

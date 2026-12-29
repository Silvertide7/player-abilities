package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.AbilityResource;
import net.silvertide.player_abilities.api.AbilityResourceAmount;
import net.silvertide.player_abilities.api.AbilityResourceColors;
import net.silvertide.player_abilities.api.AbilityResourcePersistence;
import net.silvertide.player_abilities.api.AbilityUseType;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.api.PassiveAbility;
import net.silvertide.player_abilities.api.PlayerTriggers;
import net.silvertide.player_abilities.api.ResourceAttributeGrant;
import net.silvertide.player_abilities.api.UseMovement;

import java.util.List;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID)
public final class DevAbilities {
    public static final String DEV_NAMESPACE = "player_abilities_dev";
    public static final double BOUNTY_ARMOR_TOUGHNESS_WHILE_HOLDING_ANY = 1.0;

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
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "spoils"),
                    new ResourceLoggingAbility(AbilityResource.keptWithoutDecay(1000,
                            new AbilityResourceColors(0xFF3A3010, 0xFFE8C040, 0xFFFFF0A0),
                            AbilityResourcePersistence.LOGOUT_AND_DEATH)));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "bounty"),
                    new ResourceLoggingAbility(AbilityResource.keptWithoutDecay(10,
                            new AbilityResourceColors(0xFF102A3A, 0xFF40B0E0, 0xFFA0E8FF),
                            AbilityResourcePersistence.LOGOUT),
                            List.of(ResourceAttributeGrant.atThreshold(Attributes.ARMOR_TOUGHNESS,
                                    AttributeModifier.Operation.ADD_VALUE, AbilityResourceAmount.flat(1),
                                    BOUNTY_ARMOR_TOUGHNESS_WHILE_HOLDING_ANY))));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "tempo"), tempo);
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "fervor"), fervor);
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "tempo_leap"),
                    new TempoLeapAbility(tempo));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "fervor_release"),
                    new FervorReleaseAbility(fervor));
            ResourceLoggingAbility soulShards = new ResourceLoggingAbility(AbilityResource.keptWithoutDecay(5,
                    new AbilityResourceColors(0xFF1E1438, 0xFF9060E0, 0xFFD0B0FF), AbilityResourcePersistence.LOGOUT));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "soul_shards"), soulShards);
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "soul_mend"),
                    new SoulMendAbility(soulShards));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "soul_burst"),
                    new SoulBurstAbility(soulShards));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "soul_echo"), new RecordingTriggerAbility());
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "warded_focus"),
                    new UseRuleTestAbility(UseMovement.NORMAL, ActiveAbility.DEFAULT_USE_DRIFT_ALLOWANCE_BLOCKS, false));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "twin_focus"),
                    new UseRuleTestAbility(UseMovement.NORMAL, ActiveAbility.DEFAULT_USE_DRIFT_ALLOWANCE_BLOCKS, false));
            MomentumAbility momentum = new MomentumAbility();
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "momentum"), momentum);
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "momentum_stride"),
                    new MomentumStrideAbility(momentum));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "dash"), new DashAbility());
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "lucky_dash"), new LuckyDashAbility());
            PassiveAbility reserveExpansion = new PassiveAbility() {
            };
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "reserve_expansion"), reserveExpansion);
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "reserve"),
                    new ReserveAbility(reserveExpansion));
            StancePassiveAbility ironStance = new StancePassiveAbility(DevAuras.IRON_STANCE, true);
            StancePassiveAbility berserkStance = new StancePassiveAbility(DevAuras.BERSERK_STANCE, false);
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "iron_stance"), ironStance);
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "swift_stance"),
                    new StancePassiveAbility(DevAuras.SWIFT_STANCE, true));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "berserk_stance"), berserkStance);
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "berserk_at_half_health"),
                    new StanceSwitchAbility<>(PlayerTriggers.HEALTH_DROPPED,
                            healthChange -> healthChange.droppedBelow(StanceSwitchAbility.HALF_HEALTH), berserkStance));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "iron_on_kill"),
                    new StanceSwitchAbility<>(PlayerTriggers.KILL, killed -> true, ironStance));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "war_cry"),
                    new WarCryAbility(DevAuras.WAR_CRY));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "frozen_focus"),
                    new UseRuleTestAbility(UseMovement.FROZEN, ActiveAbility.DEFAULT_USE_DRIFT_ALLOWANCE_BLOCKS, false));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "wide_focus"),
                    new UseRuleTestAbility(UseMovement.NORMAL, 3.0, false));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "grounded_focus"),
                    new UseRuleTestAbility(UseMovement.NORMAL, ActiveAbility.DEFAULT_USE_DRIFT_ALLOWANCE_BLOCKS, true));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "throwing_hooks"),
                    new ThrowingHooksAbility());
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "recording_trigger"),
                    new RecordingTriggerAbility());
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "survival_hide"), new AdventureModePassiveAbility(true));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "everyday_hide"), new AdventureModePassiveAbility(false));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "survival_focus"), new SurvivalFocusAbility());
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "survival_reflex"), new SurvivalReflexAbility());
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "unrestricted_hide"),
                    new AdventureModePassiveAbility(true));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "counting_hide_a"), new SwitchCountingPassiveAbility());
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "counting_hide_b"), new SwitchCountingPassiveAbility());
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "linked_toggle_a"),
                    new LinkedPassiveAbility("linked_toggle_b", false));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "linked_toggle_b"),
                    new LinkedPassiveAbility("linked_toggle_a", false));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "linked_revoke_a"),
                    new LinkedPassiveAbility("linked_revoke_b", true));
            helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "linked_revoke_b"),
                    new LinkedPassiveAbility("linked_revoke_a", true));
            registerWheelTest(helper, "backstab", "rogue", AbilityUseType.INSTANT, 0, 60);
            registerWheelTest(helper, "shadowstep", "rogue", AbilityUseType.INSTANT, 0, 200);
            registerWheelTest(helper, "smoke_bomb", "rogue", AbilityUseType.CHARGED, 30, 300);
            registerWheelTest(helper, "evasion", "rogue", AbilityUseType.INSTANT, 0, 400);
            registerWheelTest(helper, "poison_blade", "rogue", AbilityUseType.CHARGED, 40, 160);
            registerWheelTest(helper, "pickpocket", "rogue", AbilityUseType.INSTANT, 0, 100);
            registerWheelTest(helper, "vanish", "rogue", AbilityUseType.CHANNELED, 100, 600);
            registerWheelTest(helper, "reap", "harvest", AbilityUseType.INSTANT, 0, 40);
            registerWheelTest(helper, "replant", "harvest", AbilityUseType.INSTANT, 0, 0);
            registerWheelTest(helper, "green_thumb", "harvest", AbilityUseType.CHANNELED, 80, 240);
            registerWheelTest(helper, "scythe_sweep", "harvest", AbilityUseType.CHARGED, 20, 120);
            registerWheelTest(helper, "bountiful", "harvest", AbilityUseType.INSTANT, 0, 1200);
            registerWheelTest(helper, "vein_sense", "mining", AbilityUseType.INSTANT, 0, 200);
            registerWheelTest(helper, "tunnel", "mining", AbilityUseType.CHANNELED, 60, 300);
            registerWheelTest(helper, "ore_magnet", "mining", AbilityUseType.INSTANT, 0, 160);
            registerWheelTest(helper, "blast", "mining", AbilityUseType.CHARGED, 50, 400);
            registerWheelTest(helper, "brew_haste", "alchemy", AbilityUseType.CHARGED, 60, 200);
            registerWheelTest(helper, "transmute", "alchemy", AbilityUseType.INSTANT, 0, 800);
            registerWheelTest(helper, "distill", "alchemy", AbilityUseType.CHANNELED, 120, 300);
            registerWheelTest(helper, "volatile_flask", "alchemy", AbilityUseType.INSTANT, 0, 80);
            registerWheelTest(helper, "cleave", "combat", AbilityUseType.INSTANT, 0, 60);
            registerWheelTest(helper, "shield_bash", "combat", AbilityUseType.INSTANT, 0, 100);
            registerWheelTest(helper, "battle_cry", "combat", AbilityUseType.CHARGED, 30, 600);
            registerWheelTest(helper, "whirlwind", "combat", AbilityUseType.CHANNELED, 80, 400);
            registerWheelTest(helper, "execute", "combat", AbilityUseType.INSTANT, 0, 300);
            registerWheelTest(helper, "rally", "combat", AbilityUseType.INSTANT, 0, 900);
            registerWheelTest(helper, "charge", "combat", AbilityUseType.CHARGED, 25, 160);
            registerWheelTest(helper, "taunt", "combat", AbilityUseType.INSTANT, 0, 200);
            registerWheelTest(helper, "parry", "combat", AbilityUseType.INSTANT, 0, 40);
            registerWheelTest(helper, "second_wind", "combat", AbilityUseType.CHANNELED, 60, 1200);
            registerWheelTest(helper, "sunder", "combat", AbilityUseType.INSTANT, 0, 240);
        });
    }

    private static void registerWheelTest(RegisterEvent.RegisterHelper<Ability> helper, String name, String category,
                                          AbilityUseType useType, int useTicks, int cooldownTicks) {
        helper.register(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, "test_" + name),
                new WheelTestAbility(ResourceLocation.fromNamespaceAndPath(DEV_NAMESPACE, category), useType, useTicks, cooldownTicks));
    }
}

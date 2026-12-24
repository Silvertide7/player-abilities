package net.silvertide.player_abilities.dev;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.api.PassiveAbility;
import net.silvertide.player_abilities.api.PlayerTriggers;
import net.silvertide.player_abilities.api.TriggeredAbility;
import net.silvertide.player_abilities.config.AbilityConfig;
import net.silvertide.player_abilities.event.PlayerLifecycleHandler;

import java.util.Optional;
import java.util.UUID;

@GameTestHolder(PlayerAbilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DevAdventureModeGameTests {
    private static final String EMPTY_TEMPLATE = "empty";
    private static final ResourceLocation TEST_GRANT_SOURCE =
            ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "adventure_mode_test");

    private DevAdventureModeGameTests() {
    }

    private static Ability ability(String path) {
        return AbilityRegistry.ABILITIES.get(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, path));
    }

    private static PassiveAbility survivalOnlyPassive() {
        return (PassiveAbility) ability("survival_hide");
    }

    private static PassiveAbility passiveForEveryGameMode() {
        return (PassiveAbility) ability("everyday_hide");
    }

    private static ActiveAbility survivalOnlyActive() {
        return (ActiveAbility) ability("survival_focus");
    }

    private static TriggeredAbility<?> survivalOnlyTriggered() {
        return (TriggeredAbility<?>) ability("survival_reflex");
    }

    private static ServerPlayer newSurvivalPlayerHolding(GameTestHelper helper, Ability... abilities) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "adventure_mode_test_player"));
        player.setGameMode(GameType.SURVIVAL);
        for (Ability ability : abilities) {
            AbilityAPI.grant(player, TEST_GRANT_SOURCE, ability);
        }
        return player;
    }

    private static void switchGameModeAndTick(ServerPlayer player, GameType gameMode) {
        player.setGameMode(gameMode);
        AbilityAPI.serverTick(player);
    }

    private static boolean hasArmorBonus(ServerPlayer player) {
        return player.getAttributeValue(Attributes.ARMOR) == AdventureModePassiveAbility.ARMOR_BONUS;
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void passiveTurnsOffInAdventureModeAndBackOnAfter(GameTestHelper helper) {
        PassiveAbility passive = survivalOnlyPassive();
        ServerPlayer player = newSurvivalPlayerHolding(helper, passive);
        AbilityAPI.setResourceValue(player, passive, 5);
        helper.assertTrue(hasArmorBonus(player), "the passive did not start on");
        switchGameModeAndTick(player, GameType.ADVENTURE);
        helper.assertTrue(!hasArmorBonus(player) && AbilityAPI.getPassiveLevel(player, passive) == 0
                && !AbilityAPI.isPassiveEnabled(player, passive), "the passive stayed on in adventure mode");
        helper.assertTrue(AbilityAPI.getResourceValue(player, passive) == 0, "the passive's resource was not cleared");
        helper.assertTrue(AbilityAPI.getLevel(player, passive) == 1, "the player no longer holds the passive");
        switchGameModeAndTick(player, GameType.SURVIVAL);
        helper.assertTrue(hasArmorBonus(player) && AbilityAPI.isPassiveEnabled(player, passive),
                "the passive did not come back on");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void passiveGrantedInAdventureModeWaitsForSurvival(GameTestHelper helper) {
        ServerPlayer player = newSurvivalPlayerHolding(helper);
        switchGameModeAndTick(player, GameType.ADVENTURE);
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, survivalOnlyPassive());
        helper.assertTrue(!hasArmorBonus(player), "the passive came on when granted in adventure mode");
        switchGameModeAndTick(player, GameType.SURVIVAL);
        helper.assertTrue(hasArmorBonus(player), "the passive did not come on in survival");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void passiveThePlayerTurnedOffStaysOffAfterAdventureMode(GameTestHelper helper) {
        PassiveAbility passive = survivalOnlyPassive();
        ServerPlayer player = newSurvivalPlayerHolding(helper, passive);
        AbilityAPI.setPassiveEnabled(player, passive, false);
        switchGameModeAndTick(player, GameType.ADVENTURE);
        helper.assertTrue(!AbilityAPI.setPassiveEnabled(player, passive, true) && !hasArmorBonus(player),
                "the passive could be turned on in adventure mode");
        switchGameModeAndTick(player, GameType.SURVIVAL);
        helper.assertTrue(!AbilityAPI.isPassiveEnabled(player, passive) && !hasArmorBonus(player),
                "the player's off choice was lost");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void exclusiveGroupKeepsOnePassiveOnAcrossAdventureMode(GameTestHelper helper) {
        ServerPlayer player = newSurvivalPlayerHolding(helper, passiveForEveryGameMode(), survivalOnlyPassive());
        switchGameModeAndTick(player, GameType.ADVENTURE);
        helper.assertTrue(!hasArmorBonus(player), "a passive in the group was on after the chosen one was switched off");
        AbilityAPI.setPassiveEnabled(player, passiveForEveryGameMode(), true);
        helper.assertTrue(hasArmorBonus(player), "the unflagged passive could not be turned on in adventure mode");
        switchGameModeAndTick(player, GameType.SURVIVAL);
        helper.assertTrue(AbilityAPI.isPassiveEnabled(player, passiveForEveryGameMode())
                && !AbilityAPI.isPassiveEnabled(player, survivalOnlyPassive()) && hasArmorBonus(player),
                "leaving adventure mode did not keep exactly the chosen passive on");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void loggingInInAdventureModeLeavesThePassiveOff(GameTestHelper helper) {
        ServerPlayer player = newSurvivalPlayerHolding(helper, survivalOnlyPassive());
        player.setGameMode(GameType.ADVENTURE);
        PlayerLifecycleHandler.onLogin(new PlayerEvent.PlayerLoggedInEvent(player));
        helper.assertTrue(!hasArmorBonus(player), "the passive's saved attribute bonus survived the login");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void respawningInAdventureModeLeavesThePassiveOff(GameTestHelper helper) {
        ServerPlayer player = newSurvivalPlayerHolding(helper, survivalOnlyPassive());
        player.setGameMode(GameType.ADVENTURE);
        PlayerLifecycleHandler.onRespawn(new PlayerEvent.PlayerRespawnEvent(player, false));
        helper.assertTrue(!hasArmorBonus(player) && AbilityAPI.isSwitchedOff(player, survivalOnlyPassive()),
                "the passive was on after respawning in adventure mode");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void passiveToggledOffByAnotherPassivesHookLosesItsBonus(GameTestHelper helper) {
        assertLinkedPassivesLeaveNoArmor(helper, "linked_toggle_a", "linked_toggle_b");
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void passiveRevokedByAnotherPassivesHookLosesItsBonus(GameTestHelper helper) {
        assertLinkedPassivesLeaveNoArmor(helper, "linked_revoke_a", "linked_revoke_b");
    }

    private static void assertLinkedPassivesLeaveNoArmor(GameTestHelper helper, String firstPath, String secondPath) {
        ServerPlayer player = newSurvivalPlayerHolding(helper, ability(firstPath), ability(secondPath));
        helper.assertTrue(player.getAttributeValue(Attributes.ARMOR) > 0, "the passives did not start on");
        switchGameModeAndTick(player, GameType.ADVENTURE);
        helper.assertTrue(player.getAttributeValue(Attributes.ARMOR) == 0, "a passive kept its armor in adventure mode");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void passiveGrantedInAdventureModeDoesNotReplaceTheOneThatIsOn(GameTestHelper helper) {
        ServerPlayer player = newSurvivalPlayerHolding(helper, passiveForEveryGameMode());
        switchGameModeAndTick(player, GameType.ADVENTURE);
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, survivalOnlyPassive());
        switchGameModeAndTick(player, GameType.SURVIVAL);
        helper.assertTrue(AbilityAPI.isPassiveEnabled(player, passiveForEveryGameMode())
                && !AbilityAPI.isPassiveEnabled(player, survivalOnlyPassive()), "the passive that was on got replaced");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void datapackFalseOverridesTheCodeDefault(GameTestHelper helper) {
        ServerPlayer player = newSurvivalPlayerHolding(helper, ability("unrestricted_hide"));
        switchGameModeAndTick(player, GameType.ADVENTURE);
        helper.assertTrue(hasArmorBonus(player), "the datapack could not keep the passive on in adventure mode");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void keptResourceSurvivesAdventureModeWithoutItsBonus(GameTestHelper helper) {
        Ability bounty = ability("bounty");
        ServerPlayer player = newSurvivalPlayerHolding(helper, bounty);
        AbilityAPI.setResourceValue(player, bounty, 4);
        switchGameModeAndTick(player, GameType.ADVENTURE);
        helper.assertTrue(AbilityAPI.getResourceValue(player, bounty) == 4, "the kept resource was lost");
        helper.assertTrue(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 0, "the resource kept its bonus");
        switchGameModeAndTick(player, GameType.SURVIVAL);
        helper.assertTrue(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS)
                == DevAbilities.BOUNTY_ARMOR_TOUGHNESS_WHILE_HOLDING_ANY, "the resource's bonus did not return");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void activeIsRefusedInAdventureModeAndAUseInProgressIsCancelled(GameTestHelper helper) {
        ActiveAbility active = survivalOnlyActive();
        ServerPlayer player = newSurvivalPlayerHolding(helper, active);
        helper.assertTrue(AbilityAPI.use(player, active), "the ability could not be used in survival");
        switchGameModeAndTick(player, GameType.ADVENTURE);
        helper.assertTrue(AbilityAPI.getActiveUse(player).isEmpty(), "the use in progress was not cancelled");
        helper.assertTrue(AbilityAPI.getCharges(player, active) == 1, "the cancelled use spent a charge");
        helper.assertTrue(!AbilityAPI.use(player, active), "the ability could be used in adventure mode");
        switchGameModeAndTick(player, GameType.SURVIVAL);
        helper.assertTrue(AbilityAPI.use(player, active), "the ability could not be used after adventure mode");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void effectEndsInAdventureModeButTheCooldownStays(GameTestHelper helper) {
        ActiveAbility active = survivalOnlyActive();
        ServerPlayer player = newSurvivalPlayerHolding(helper, active);
        AbilityAPI.use(player, active);
        AbilityAPI.finishUse(player);
        helper.assertTrue(AbilityAPI.getActiveEffects(player).containsKey(active), "the effect did not start");
        switchGameModeAndTick(player, GameType.ADVENTURE);
        helper.assertTrue(!AbilityAPI.getActiveEffects(player).containsKey(active), "the effect kept running");
        AbilityAPI.activateEffect(player, active, 1, 100);
        helper.assertTrue(!AbilityAPI.getActiveEffects(player).containsKey(active), "a new effect started");
        helper.assertTrue(AbilityAPI.getCooldown(player, active).isPresent(), "the cooldown was lost");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void triggeredAbilityDoesNotFireInAdventureMode(GameTestHelper helper) {
        ServerPlayer player = newSurvivalPlayerHolding(helper, survivalOnlyTriggered());
        switchGameModeAndTick(player, GameType.ADVENTURE);
        helper.assertTrue(!AbilityAPI.fireTrigger(PlayerTriggers.JUMP, player), "the ability fired in adventure mode");
        helper.assertTrue(AbilityAPI.getCharges(player, survivalOnlyTriggered()) == 1, "a charge was spent");
        switchGameModeAndTick(player, GameType.SURVIVAL);
        helper.assertTrue(AbilityAPI.fireTrigger(PlayerTriggers.JUMP, player), "the ability did not fire in survival");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void disabledInAdventureModeParsesFromConfig(GameTestHelper helper) {
        AbilityConfig config = AbilityConfig.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"disabled_in_adventure_mode\": true}")).getOrThrow();
        helper.assertTrue(config.categoryAndSwitching().disabledInAdventureMode().equals(Optional.of(true)),
                "disabled_in_adventure_mode did not parse");
        helper.succeed();
    }
}

package net.silvertide.player_abilities.dev;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.api.PassiveAbility;
import net.silvertide.player_abilities.api.PlayerTriggers;
import net.silvertide.player_abilities.api.aura.AuraAPI;
import net.silvertide.player_abilities.config.AbilityConfig;
import net.silvertide.player_abilities.config.AbilityConfigs;

import java.util.Optional;
import java.util.UUID;

@GameTestHolder(PlayerAbilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DevExclusiveGroupGameTests {
    private static final String EMPTY_TEMPLATE = "empty";
    private static final ResourceLocation TEST_GRANT_SOURCE =
            ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "exclusive_group_test");

    private DevExclusiveGroupGameTests() {
    }

    private static PassiveAbility passive(String path) {
        return (PassiveAbility) AbilityRegistry.ABILITIES.get(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, path));
    }

    private static ActiveAbility warCry() {
        return (ActiveAbility) AbilityRegistry.ABILITIES.get(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "war_cry"));
    }

    private static ServerPlayer newPlayer(GameTestHelper helper) {
        return FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "exclusive_group_test_player"));
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void grantingASecondStanceTurnsTheFirstOff(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, passive("momentum"));
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, passive("iron_stance"));
        helper.assertTrue(AuraAPI.hasAura(player, DevAuras.IRON_STANCE), "first stance did not start its aura");
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, passive("swift_stance"));
        helper.assertTrue(!AbilityAPI.isPassiveEnabled(player, passive("iron_stance")), "first stance stayed on");
        helper.assertTrue(!AuraAPI.hasAura(player, DevAuras.IRON_STANCE), "first stance's aura kept running");
        helper.assertTrue(AuraAPI.hasAura(player, DevAuras.SWIFT_STANCE), "second stance did not start its aura");
        helper.assertTrue(AbilityAPI.isPassiveEnabled(player, passive("momentum")), "a passive outside the group was turned off");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void togglingAStanceBackOnSwapsTheAuras(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, passive("iron_stance"));
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, passive("swift_stance"));
        AbilityAPI.setPassiveEnabled(player, passive("iron_stance"), true);
        helper.assertTrue(!AbilityAPI.isPassiveEnabled(player, passive("swift_stance")), "swift stance stayed on");
        helper.assertTrue(AuraAPI.hasAura(player, DevAuras.IRON_STANCE) && !AuraAPI.hasAura(player, DevAuras.SWIFT_STANCE),
                "the auras did not swap");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void activeEffectAndPassivesInAGroupTurnEachOtherOff(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, passive("iron_stance"));
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, warCry());
        helper.assertTrue(AbilityAPI.use(player, warCry()), "war cry was refused");
        helper.assertTrue(!AbilityAPI.isPassiveEnabled(player, passive("iron_stance")), "using war cry left the stance on");
        helper.assertTrue(AuraAPI.hasAura(player, DevAuras.WAR_CRY) && !AuraAPI.hasAura(player, DevAuras.IRON_STANCE),
                "war cry did not replace the stance's aura");
        AbilityAPI.setPassiveEnabled(player, passive("iron_stance"), true);
        helper.assertTrue(AbilityAPI.getActiveEffects(player).get(warCry()) == null, "turning the stance on left war cry's effect");
        helper.assertTrue(!AuraAPI.hasAura(player, DevAuras.WAR_CRY) && AuraAPI.hasAura(player, DevAuras.IRON_STANCE),
                "the stance did not replace war cry's aura");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void triggersSwitchAStanceThePlayerCannotToggle(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, passive("iron_stance"));
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, passive("berserk_stance"));
        helper.assertTrue(!AbilityAPI.isPassiveEnabled(player, passive("berserk_stance"))
                && AbilityAPI.isPassiveEnabled(player, passive("iron_stance")), "granting a locked stance replaced the stance already on");
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, AbilityRegistry.ABILITIES.get(
                ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "berserk_at_half_health")));
        helper.assertTrue(!AbilityConfigs.playerToggleable(passive("berserk_stance")), "berserk stance is toggleable by hand");
        helper.assertTrue(AbilityConfigs.playerToggleable(passive("iron_stance")), "iron stance is not toggleable by hand");
        float maxHealth = player.getMaxHealth();
        AbilityAPI.fireTrigger(PlayerTriggers.HEALTH_DROPPED, player,
                new PlayerTriggers.HealthChange(maxHealth, maxHealth * 0.75f, maxHealth));
        helper.assertTrue(!AbilityAPI.isPassiveEnabled(player, passive("berserk_stance")), "a drop above half switched stance");
        AbilityAPI.fireTrigger(PlayerTriggers.HEALTH_DROPPED, player,
                new PlayerTriggers.HealthChange(maxHealth * 0.75f, maxHealth * 0.25f, maxHealth));
        helper.assertTrue(AbilityAPI.isPassiveEnabled(player, passive("berserk_stance"))
                && !AbilityAPI.isPassiveEnabled(player, passive("iron_stance")), "dropping below half did not switch to berserk");
        helper.assertTrue(AuraAPI.hasAura(player, DevAuras.BERSERK_STANCE) && !AuraAPI.hasAura(player, DevAuras.IRON_STANCE),
                "the auras did not follow the stance switch");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void lockedStanceStartsOnWhenNothingElseInItsGroupIs(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, passive("berserk_stance"));
        helper.assertTrue(AbilityAPI.isPassiveEnabled(player, passive("berserk_stance"))
                && AuraAPI.hasAura(player, DevAuras.BERSERK_STANCE), "the only stance did not start on");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void lockedStanceRegrantedAloneStartsOnDespiteAnOldOffFlag(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, passive("iron_stance"));
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, passive("berserk_stance"));
        AbilityAPI.revoke(player, TEST_GRANT_SOURCE, passive("berserk_stance"));
        AbilityAPI.revoke(player, TEST_GRANT_SOURCE, passive("iron_stance"));
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, passive("berserk_stance"));
        helper.assertTrue(AbilityAPI.isPassiveEnabled(player, passive("berserk_stance"))
                && AuraAPI.hasAura(player, DevAuras.BERSERK_STANCE), "the regranted stance kept its old off flag");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void playerToggleableParsesFromConfig(GameTestHelper helper) {
        AbilityConfig config = AbilityConfig.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"player_toggleable\": false}")).getOrThrow();
        helper.assertTrue(config.categoryAndSwitching().playerToggleable().equals(Optional.of(false)),
                "player_toggleable did not parse");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void exclusiveGroupAndCategoryParseTogetherFromConfig(GameTestHelper helper) {
        AbilityConfig config = AbilityConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"category\": \"player_abilities_dev:combat\", \"exclusive_group\": \"player_abilities_dev:stances\"}")).getOrThrow();
        helper.assertTrue(config.categoryAndSwitching().category().equals(Optional.of(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "combat"))),
                "category did not parse");
        helper.assertTrue(config.categoryAndSwitching().exclusiveGroup().equals(Optional.of(StancePassiveAbility.STANCE_GROUP)),
                "exclusive_group did not parse");
        helper.succeed();
    }
}

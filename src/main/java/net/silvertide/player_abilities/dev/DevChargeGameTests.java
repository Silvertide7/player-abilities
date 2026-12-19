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
import net.silvertide.player_abilities.api.Cooldown;

import java.util.UUID;

@GameTestHolder(PlayerAbilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DevChargeGameTests {
    private static final String EMPTY_TEMPLATE = "empty";
    private static final ResourceLocation TEST_GRANT_SOURCE =
            ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "charge_test");

    private DevChargeGameTests() {
    }

    private static ActiveAbility dash() {
        return (ActiveAbility) AbilityRegistry.ABILITIES.get(
                ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "dash"));
    }

    private static ServerPlayer playerWithDash(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "charge_test_player"));
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, dash());
        return player;
    }

    private static void tick(ServerPlayer player, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            player.tickCount++;
            AbilityAPI.serverTick(player);
        }
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void eachUseSpendsOneChargeAndUseIsBlockedAtZero(GameTestHelper helper) {
        ServerPlayer player = playerWithDash(helper);
        helper.assertTrue(AbilityAPI.getCharges(player, dash()) == DashAbility.MAX_CHARGES, "did not start full");
        for (int use = 1; use <= DashAbility.MAX_CHARGES; use++) {
            helper.assertTrue(AbilityAPI.use(player, dash()), "use " + use + " was refused with charges left");
            helper.assertTrue(AbilityAPI.getCharges(player, dash()) == DashAbility.MAX_CHARGES - use,
                    "use " + use + " did not spend exactly one charge");
        }
        helper.assertTrue(!AbilityAPI.use(player, dash()), "use was allowed with no charges");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void chargesRechargeOneAtATimeUntilFull(GameTestHelper helper) {
        ServerPlayer player = playerWithDash(helper);
        AbilityAPI.use(player, dash());
        AbilityAPI.use(player, dash());
        tick(player, DashAbility.RECHARGE_TICKS);
        helper.assertTrue(AbilityAPI.getCharges(player, dash()) == DashAbility.MAX_CHARGES - 1,
                "one recharge did not restore exactly one charge");
        tick(player, DashAbility.RECHARGE_TICKS);
        helper.assertTrue(AbilityAPI.getCharges(player, dash()) == DashAbility.MAX_CHARGES, "did not refill");
        helper.assertTrue(AbilityAPI.getCooldown(player, dash()).isEmpty(), "full ability kept a recharge running");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void setCooldownLocksOutEveryChargeAndZeroRefills(GameTestHelper helper) {
        ServerPlayer player = playerWithDash(helper);
        AbilityAPI.use(player, dash());
        AbilityAPI.setCooldown(player, dash(), 200);
        helper.assertTrue(AbilityAPI.getCharges(player, dash()) == 0, "setCooldown left charges available");
        helper.assertTrue(!AbilityAPI.use(player, dash()), "locked-out ability could be used");
        AbilityAPI.setCooldown(player, dash(), 0);
        helper.assertTrue(AbilityAPI.getCharges(player, dash()) == DashAbility.MAX_CHARGES, "setCooldown(0) did not refill");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void addChargesRefundsAndClearsTheRechargeAtFull(GameTestHelper helper) {
        ServerPlayer player = playerWithDash(helper);
        AbilityAPI.use(player, dash());
        AbilityAPI.use(player, dash());
        AbilityAPI.use(player, dash());
        AbilityAPI.addCharges(player, dash(), 1);
        helper.assertTrue(AbilityAPI.getCharges(player, dash()) == 1, "refund did not restore one charge");
        AbilityAPI.addCharges(player, dash(), 10);
        helper.assertTrue(AbilityAPI.getCharges(player, dash()) == DashAbility.MAX_CHARGES, "refund overfilled or underfilled");
        helper.assertTrue(AbilityAPI.getCooldown(player, dash()).isEmpty(), "full ability kept a recharge running");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void spendChargeTakesOneChargeAndRefusesAtZero(GameTestHelper helper) {
        ServerPlayer player = playerWithDash(helper);
        for (int spend = 1; spend <= DashAbility.MAX_CHARGES; spend++) {
            helper.assertTrue(AbilityAPI.spendCharge(player, dash()), "spend " + spend + " was refused with charges left");
            helper.assertTrue(AbilityAPI.getCharges(player, dash()) == DashAbility.MAX_CHARGES - spend,
                    "spend " + spend + " did not take exactly one charge");
        }
        helper.assertTrue(!AbilityAPI.spendCharge(player, dash()), "spend was allowed with no charges");
        AbilityAPI.revoke(player, TEST_GRANT_SOURCE, dash());
        helper.assertTrue(!AbilityAPI.spendCharge(player, dash()), "spend was allowed on an ability not held");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void cooldownSavedBeforeChargesDecodesAsLockedOutSingleCharge(GameTestHelper helper) {
        Cooldown loaded = Cooldown.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"total\": 100, \"remaining\": 40}")).getOrThrow();
        helper.assertTrue(loaded.equals(new Cooldown(100, 40, 0, 1, 100)), "old save decoded as " + loaded);
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void singleChargeAbilityIsBlockedUntilItsCooldownEnds(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "charge_test_player"));
        ActiveAbility backstab = (ActiveAbility) AbilityRegistry.ABILITIES.get(
                ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "test_backstab"));
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, backstab);
        helper.assertTrue(AbilityAPI.use(player, backstab), "first use was refused");
        helper.assertTrue(!AbilityAPI.use(player, backstab), "single-charge ability was usable again at once");
        int cooldownTicks = AbilityAPI.getCooldown(player, backstab).orElseThrow().totalTicks();
        tick(player, cooldownTicks);
        helper.assertTrue(AbilityAPI.getCooldown(player, backstab).isEmpty(), "cooldown did not clear");
        helper.assertTrue(AbilityAPI.use(player, backstab), "ability was not usable after its cooldown");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void spendingWhileRechargingDoesNotRestartTheRecharge(GameTestHelper helper) {
        ServerPlayer player = playerWithDash(helper);
        AbilityAPI.use(player, dash());
        tick(player, DashAbility.RECHARGE_TICKS / 2);
        AbilityAPI.use(player, dash());
        helper.assertTrue(AbilityAPI.getCooldown(player, dash()).orElseThrow().remainingTicks()
                == DashAbility.RECHARGE_TICKS / 2, "spending a second charge restarted the running recharge");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void chargesAfterALockoutRechargeAtTheNormalRate(GameTestHelper helper) {
        ServerPlayer player = playerWithDash(helper);
        AbilityAPI.setCooldown(player, dash(), DashAbility.RECHARGE_TICKS * 4);
        tick(player, DashAbility.RECHARGE_TICKS * 4);
        helper.assertTrue(AbilityAPI.getCharges(player, dash()) == 1, "lockout did not return one charge");
        tick(player, DashAbility.RECHARGE_TICKS);
        helper.assertTrue(AbilityAPI.getCharges(player, dash()) == 2,
                "the lockout length was reused for the next charge");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void loweringThenRestoringMaxChargesGivesNoChargesBack(GameTestHelper helper) {
        int rechargeTicks = 20;
        Cooldown allThreeSpent = new Cooldown(rechargeTicks, rechargeTicks, 0, 3, rechargeTicks);
        Cooldown restored = allThreeSpent.withLimits(1, rechargeTicks).withLimits(3, rechargeTicks);
        helper.assertTrue(restored.availableCharges() == 0,
                "a 3 to 1 to 3 max toggle gave back " + restored.availableCharges() + " charges");
        Cooldown oneOfThreeLeft = new Cooldown(rechargeTicks, rechargeTicks, 1, 3, rechargeTicks);
        helper.assertTrue(oneOfThreeLeft.withLimits(1, rechargeTicks).withLimits(3, rechargeTicks).availableCharges() == 1,
                "a 3 to 1 to 3 max toggle changed one available charge");
        Cooldown loweredToOne = allThreeSpent.withLimits(1, rechargeTicks);
        helper.assertTrue(loweredToOne.availableCharges() == 0, "a negative charge balance was reported as available");
        helper.assertTrue(loweredToOne.withChargesAdded(1).withLimits(3, rechargeTicks).availableCharges() == 1,
                "adding a charge while charges were owed cancelled the debt");
        helper.assertTrue(!loweredToOne.withOneChargeRestoredAndTimerRestarted().withOneChargeRestoredAndTimerRestarted()
                .hasChargeAvailable(), "charges still owed were skipped when recharging");
        helper.assertTrue(loweredToOne.withOneChargeRestoredAndTimerRestarted().withOneChargeRestoredAndTimerRestarted()
                .withOneChargeRestoredAndTimerRestarted().isFull(), "recharging every spent charge did not fill the ability");
        helper.succeed();
    }
}

package net.silvertide.player_abilities.dev;

import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityAttributes;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.api.Cooldown;
import net.silvertide.player_abilities.data.AbilityAttachments;

import java.util.UUID;

@GameTestHolder(PlayerAbilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DevPlayerAdjustGameTests {
    private static final String EMPTY_TEMPLATE = "empty";
    private static final ResourceLocation TEST_GRANT_SOURCE =
            ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "player_adjust_test");
    private static final double HALVED_COOLDOWN_ATTRIBUTE_VALUE = 1.5;

    private DevPlayerAdjustGameTests() {
    }

    private static ActiveAbility luckyDash() {
        return (ActiveAbility) AbilityRegistry.ABILITIES.get(
                ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "lucky_dash"));
    }

    private static ServerPlayer playerWithLuckyDash(GameTestHelper helper, boolean lucky) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "player_adjust_test_player"));
        setLucky(player, lucky);
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, luckyDash());
        return player;
    }

    private static void setLucky(ServerPlayer player, boolean lucky) {
        player.getAttribute(Attributes.LUCK).setBaseValue(lucky ? 1 : 0);
    }

    private static void tick(ServerPlayer player, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            AbilityAPI.serverTick(player);
        }
    }

    private static int holdTicksRemaining(ServerPlayer player) {
        return player.getData(AbilityAttachments.ABILITY_DATA).getResourceState(luckyDash()).getHoldTicksRemaining();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void unadjustedAbilityUsesTheResolvedNumbers(GameTestHelper helper) {
        ServerPlayer player = playerWithLuckyDash(helper, false);
        helper.assertTrue(AbilityAPI.getMaxCharges(player, luckyDash()) == LuckyDashAbility.MAX_CHARGES,
                "max charges changed without an adjustment");
        AbilityAPI.use(player, luckyDash());
        helper.assertTrue(AbilityAPI.getCooldown(player, luckyDash()).orElseThrow().totalTicks()
                == LuckyDashAbility.RECHARGE_TICKS, "recharge changed without an adjustment");
        helper.assertTrue(AbilityAPI.getActiveEffects(player).get(luckyDash()).getRemainingTicks()
                == LuckyDashAbility.EFFECT_DURATION_TICKS, "effect duration changed without an adjustment");
        helper.assertTrue(holdTicksRemaining(player) == LuckyDashAbility.RESOURCE_HOLD_TICKS,
                "resource hold changed without an adjustment");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void adjustedMaxChargesHoldsAnExtraChargeThatRechargesOneAtATime(GameTestHelper helper) {
        ServerPlayer player = playerWithLuckyDash(helper, true);
        int adjustedMaxCharges = LuckyDashAbility.MAX_CHARGES + 1;
        int adjustedRechargeTicks = LuckyDashAbility.RECHARGE_TICKS - LuckyDashAbility.LUCKY_COOLDOWN_REDUCTION_TICKS;
        helper.assertTrue(AbilityAPI.getCharges(player, luckyDash()) == adjustedMaxCharges, "extra charge was not held");
        for (int use = 1; use <= adjustedMaxCharges; use++) {
            helper.assertTrue(AbilityAPI.use(player, luckyDash()), "use " + use + " was refused with charges left");
        }
        helper.assertTrue(!AbilityAPI.use(player, luckyDash()), "use was allowed with no charges");
        for (int recharged = 1; recharged <= adjustedMaxCharges; recharged++) {
            tick(player, adjustedRechargeTicks);
            helper.assertTrue(AbilityAPI.getCharges(player, luckyDash()) == recharged,
                    "recharge " + recharged + " did not restore exactly one charge at the adjusted rate");
        }
        helper.assertTrue(AbilityAPI.getCooldown(player, luckyDash()).isEmpty(), "full ability kept a recharge running");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void gainingTheAdjustmentWhileFullAddsTheChargeAtOnceAndLosingItClamps(GameTestHelper helper) {
        ServerPlayer player = playerWithLuckyDash(helper, false);
        setLucky(player, true);
        AbilityAPI.refreshChargeLimits(player);
        helper.assertTrue(player.getData(AbilityAttachments.ABILITY_DATA).getAvailableCharges(luckyDash())
                == LuckyDashAbility.MAX_CHARGES + 1, "gaining the adjustment while full did not add the charge");
        setLucky(player, false);
        AbilityAPI.refreshChargeLimits(player);
        helper.assertTrue(player.getData(AbilityAttachments.ABILITY_DATA).getAvailableCharges(luckyDash())
                == LuckyDashAbility.MAX_CHARGES, "losing the adjustment did not clamp the charges");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void gainingTheAdjustmentWhileRechargingAddsAnAvailableChargeAndKeepsTheRecharge(GameTestHelper helper) {
        ServerPlayer player = playerWithLuckyDash(helper, false);
        AbilityAPI.use(player, luckyDash());
        tick(player, 10);
        int remainingBefore = AbilityAPI.getCooldown(player, luckyDash()).orElseThrow().remainingTicks();
        setLucky(player, true);
        AbilityAPI.refreshChargeLimits(player);
        helper.assertTrue(AbilityAPI.getCharges(player, luckyDash()) == LuckyDashAbility.MAX_CHARGES,
                "the new charge was not available while recharging");
        Cooldown afterGain = AbilityAPI.getCooldown(player, luckyDash()).orElseThrow();
        helper.assertTrue(afterGain.maxCharges() == LuckyDashAbility.MAX_CHARGES + 1, "max charges was not raised");
        helper.assertTrue(afterGain.remainingTicks() == remainingBefore, "the running recharge was restarted");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void togglingTheAdjustmentWhileRechargingRefillsNothing(GameTestHelper helper) {
        ServerPlayer player = playerWithLuckyDash(helper, false);
        AbilityAPI.use(player, luckyDash());
        AbilityAPI.use(player, luckyDash());
        for (int toggle = 0; toggle < 2; toggle++) {
            setLucky(player, true);
            AbilityAPI.refreshChargeLimits(player);
            setLucky(player, false);
            AbilityAPI.refreshChargeLimits(player);
        }
        helper.assertTrue(AbilityAPI.getCharges(player, luckyDash()) == 0, "toggling the adjustment refilled charges");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void cooldownAttributeAppliesAfterTheAdjustedCooldown(GameTestHelper helper) {
        ServerPlayer player = playerWithLuckyDash(helper, true);
        player.getAttribute(AbilityAttributes.ABILITY_COOLDOWN).setBaseValue(HALVED_COOLDOWN_ATTRIBUTE_VALUE);
        AbilityAPI.use(player, luckyDash());
        int expectedTicks = (LuckyDashAbility.RECHARGE_TICKS - LuckyDashAbility.LUCKY_COOLDOWN_REDUCTION_TICKS) / 2;
        helper.assertTrue(AbilityAPI.getCooldown(player, luckyDash()).orElseThrow().totalTicks() == expectedTicks,
                "cooldown attribute was not applied to the adjusted cooldown");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void adjustedEffectDurationEndsTheEffectLater(GameTestHelper helper) {
        ServerPlayer player = playerWithLuckyDash(helper, true);
        AbilityAPI.use(player, luckyDash());
        tick(player, LuckyDashAbility.EFFECT_DURATION_TICKS + 1);
        helper.assertTrue(AbilityAPI.getActiveEffects(player).containsKey(luckyDash()),
                "effect ended at the unadjusted duration");
        tick(player, LuckyDashAbility.LUCKY_EFFECT_EXTENSION_TICKS);
        helper.assertTrue(!AbilityAPI.getActiveEffects(player).containsKey(luckyDash()),
                "effect outlived the adjusted duration");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void adjustedHoldLengthensTheHoldAndASpendDoesNotRestartIt(GameTestHelper helper) {
        ServerPlayer player = playerWithLuckyDash(helper, true);
        int adjustedHoldTicks = LuckyDashAbility.RESOURCE_HOLD_TICKS + LuckyDashAbility.LUCKY_HOLD_EXTENSION_TICKS;
        int ticksBeforeSpend = 30;
        AbilityAPI.use(player, luckyDash());
        AbilityAPI.use(player, luckyDash());
        helper.assertTrue(holdTicksRemaining(player) == adjustedHoldTicks, "hold was not lengthened");
        tick(player, ticksBeforeSpend);
        AbilityAPI.addResourceValue(player, luckyDash(), -1);
        helper.assertTrue(holdTicksRemaining(player) == adjustedHoldTicks - ticksBeforeSpend,
                "a spend restarted the hold");
        helper.succeed();
    }
}

package net.silvertide.player_abilities.dev;

import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityAttributes;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.AbilityResourceAmount;
import net.silvertide.player_abilities.api.AbilityResourceCost;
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
    private static final int RECONCILE_INTERVAL_TICKS = 100;
    private static final int LUCK_EFFECT_DURATION_TICKS = 1000;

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
            player.tickCount++;
            AbilityAPI.serverTick(player);
        }
    }

    private static void tickLikeTheServer(ServerPlayer player) {
        player.tickCount++;
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Pre(player));
        player.getAttributes().getAttributesToUpdate().clear();
        AbilityAPI.serverTick(player);
    }

    private static ServerPlayer settledPlayerWithLuckyDash(GameTestHelper helper, boolean lucky) {
        ServerPlayer player = playerWithLuckyDash(helper, lucky);
        player.tickCount = 1;
        tickLikeTheServer(player);
        return player;
    }

    private static int availableCharges(ServerPlayer player) {
        return player.getData(AbilityAttachments.ABILITY_DATA).getAvailableCharges(luckyDash());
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
        helper.assertTrue(AbilityAPI.getResourceMaxValue(player, luckyDash()) == LuckyDashAbility.RESOURCE_MAX_VALUE,
                "resource max changed without an adjustment");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void adjustedResourceMaxValueHoldsMoreAndLosingItClampsTheValueOnTheNextTick(GameTestHelper helper) {
        ServerPlayer player = settledPlayerWithLuckyDash(helper, true);
        int adjustedMaxValue = LuckyDashAbility.RESOURCE_MAX_VALUE + LuckyDashAbility.LUCKY_MAX_VALUE_EXTENSION;
        AbilityResourceCost fullBarCost = new AbilityResourceCost(luckyDash(), AbilityResourceAmount.FULL,
                AbilityResourceAmount.NONE);
        helper.assertTrue(AbilityAPI.getResourceMaxValue(player, luckyDash()) == adjustedMaxValue,
                "resource max was not raised");
        AbilityAPI.setResourceValue(player, luckyDash(), LuckyDashAbility.RESOURCE_MAX_VALUE);
        helper.assertTrue(!AbilityAPI.meetsResourceCost(player, fullBarCost),
                "a full bar cost was met at the unadjusted max");
        helper.assertTrue(AbilityAPI.setResourceValue(player, luckyDash(), Integer.MAX_VALUE) == adjustedMaxValue,
                "the value was not clamped to the adjusted max");
        helper.assertTrue(AbilityAPI.meetsResourceCost(player, fullBarCost), "a full bar cost was not met at the adjusted max");
        setLucky(player, false);
        tickLikeTheServer(player);
        helper.assertTrue(AbilityAPI.getResourceValue(player, luckyDash()) == LuckyDashAbility.RESOURCE_MAX_VALUE,
                "losing the adjustment did not clamp the value on the next tick");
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

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void attributeChangeIsPickedUpOnTheNextTick(GameTestHelper helper) {
        ServerPlayer player = settledPlayerWithLuckyDash(helper, false);
        setLucky(player, true);
        tickLikeTheServer(player);
        helper.assertTrue(availableCharges(player) == LuckyDashAbility.MAX_CHARGES + 1,
                "raising luck did not add the charge on the next tick");
        setLucky(player, false);
        tickLikeTheServer(player);
        helper.assertTrue(availableCharges(player) == LuckyDashAbility.MAX_CHARGES,
                "lowering luck did not take the charge away on the next tick");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void effectChangesMarkPlayerLimitsStaleWithoutAnAttributeCheck(GameTestHelper helper) {
        ServerPlayer player = settledPlayerWithLuckyDash(helper, false);
        player.addEffect(new MobEffectInstance(MobEffects.LUCK, LUCK_EFFECT_DURATION_TICKS));
        player.getAttributes().getAttributesToUpdate().clear();
        AbilityAPI.serverTick(player);
        helper.assertTrue(availableCharges(player) == LuckyDashAbility.MAX_CHARGES + 1,
                "adding an effect did not refresh charge limits");
        player.removeEffect(MobEffects.LUCK);
        AbilityAPI.serverTick(player);
        helper.assertTrue(availableCharges(player) == LuckyDashAbility.MAX_CHARGES,
                "removing an effect did not refresh charge limits");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void markingPlayerLimitsStaleRefreshesChargeLimitsOnTheNextTick(GameTestHelper helper) {
        ServerPlayer player = settledPlayerWithLuckyDash(helper, false);
        int callsBefore = LuckyDashAbility.maxChargesAdjustCallCount;
        AbilityAPI.markPlayerLimitsStale(player);
        AbilityAPI.markPlayerLimitsStale(player);
        tickLikeTheServer(player);
        helper.assertTrue(LuckyDashAbility.maxChargesAdjustCallCount == callsBefore + 1,
                "repeated marks did not collapse into one refresh");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void unchangedPlayerIsOnlyRefreshedByTheReconcileInterval(GameTestHelper helper) {
        ServerPlayer player = settledPlayerWithLuckyDash(helper, true);
        int callsBefore = LuckyDashAbility.maxChargesAdjustCallCount;
        while (player.tickCount < RECONCILE_INTERVAL_TICKS - 1) {
            tickLikeTheServer(player);
        }
        helper.assertTrue(LuckyDashAbility.maxChargesAdjustCallCount == callsBefore,
                "an unchanged player was refreshed between reconcile intervals");
        tickLikeTheServer(player);
        helper.assertTrue(LuckyDashAbility.maxChargesAdjustCallCount == callsBefore + 1,
                "the reconcile interval did not refresh exactly once");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void durabilityLossDoesNotRefreshButAnItemSwapDoes(GameTestHelper helper) {
        ServerPlayer player = settledPlayerWithLuckyDash(helper, false);
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        ItemStack wornPickaxe = pickaxe.copy();
        wornPickaxe.setDamageValue(1);
        int callsBefore = LuckyDashAbility.maxChargesAdjustCallCount;
        NeoForge.EVENT_BUS.post(new LivingEquipmentChangeEvent(player, EquipmentSlot.MAINHAND, pickaxe, wornPickaxe));
        tickLikeTheServer(player);
        helper.assertTrue(LuckyDashAbility.maxChargesAdjustCallCount == callsBefore,
                "durability loss refreshed charge limits");
        NeoForge.EVENT_BUS.post(new LivingEquipmentChangeEvent(player, EquipmentSlot.MAINHAND, wornPickaxe,
                new ItemStack(Items.IRON_SWORD)));
        tickLikeTheServer(player);
        helper.assertTrue(LuckyDashAbility.maxChargesAdjustCallCount == callsBefore + 1,
                "swapping the held item did not refresh charge limits");
        helper.succeed();
    }
}

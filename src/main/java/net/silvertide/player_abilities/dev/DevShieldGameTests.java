package net.silvertide.player_abilities.dev;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.shield.Shield;
import net.silvertide.player_abilities.api.shield.ShieldAPI;
import net.silvertide.player_abilities.api.shield.ShieldEndReason;
import net.silvertide.player_abilities.api.shield.ShieldInstance;

@GameTestHolder(PlayerAbilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DevShieldGameTests {
    private static final String EMPTY_TEMPLATE = "empty";
    private static final BlockPos SPAWN_POSITION = new BlockPos(1, 1, 1);
    private static final int LONG_DURATION_TICKS = 400;
    private static final float HEALTH_TOLERANCE = 0.001f;

    private DevShieldGameTests() {
    }

    private static Pig spawnPig(GameTestHelper helper) {
        return helper.spawnWithNoFreeWill(EntityType.PIG, SPAWN_POSITION);
    }

    private static void hurtIgnoringInvulnerability(LivingEntity target, DamageSource source, float amount) {
        target.invulnerableTime = 0;
        target.hurt(source, amount);
    }

    private static void applyLong(LivingEntity target, Shield shield, float amount) {
        ShieldAPI.apply(target, shield, null, amount, LONG_DURATION_TICKS, AbilityAPI.MIN_LEVEL);
    }

    private static float amountOf(LivingEntity target, Shield shield) {
        return ShieldAPI.getShield(target, shield, null).map(ShieldInstance::getAmount).orElse(0.0f);
    }

    private static void assertNear(GameTestHelper helper, float expected, float actual, String message) {
        helper.assertTrue(Math.abs(expected - actual) < HEALTH_TOLERANCE, message + ": expected " + expected + ", got " + actual);
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void shieldAbsorbsBeforeHealthAndBreaks(GameTestHelper helper) {
        Pig pig = spawnPig(helper);
        float startHealth = pig.getHealth();
        applyLong(pig, DevShields.BULWARK, 4);
        hurtIgnoringInvulnerability(pig, pig.damageSources().generic(), 6);
        assertNear(helper, startHealth - 2, pig.getHealth(), "only damage past the shield should reach health");
        helper.assertTrue(!ShieldAPI.hasShield(pig, DevShields.BULWARK), "depleted shield was not removed");
        helper.assertTrue(DevShields.BULWARK_END_REASON_BY_TARGET.get(pig.getUUID()) == ShieldEndReason.BROKEN,
                "depleted shield did not end as broken");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void higherPriorityShieldDrainsFirst(GameTestHelper helper) {
        Pig pig = spawnPig(helper);
        float startHealth = pig.getHealth();
        applyLong(pig, DevShields.WARD, 5);
        applyLong(pig, DevShields.BULWARK, 5);
        hurtIgnoringInvulnerability(pig, pig.damageSources().generic(), 3);
        assertNear(helper, 2, amountOf(pig, DevShields.BULWARK), "higher priority shield was not drained first");
        assertNear(helper, 5, amountOf(pig, DevShields.WARD), "lower priority shield was drained too early");
        assertNear(helper, startHealth, pig.getHealth(), "absorbed damage reached health");
        assertNear(helper, 7, ShieldAPI.getTotalAbsorb(pig), "total absorb is wrong");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void shieldOnlyAbsorbsDamageItAccepts(GameTestHelper helper) {
        Pig pig = spawnPig(helper);
        float startHealth = pig.getHealth();
        applyLong(pig, DevShields.FIRE_WARD, 5);
        hurtIgnoringInvulnerability(pig, pig.damageSources().generic(), 3);
        assertNear(helper, startHealth - 3, pig.getHealth(), "fire ward absorbed non fire damage");
        assertNear(helper, 5, amountOf(pig, DevShields.FIRE_WARD), "fire ward lost amount to non fire damage");
        hurtIgnoringInvulnerability(pig, pig.damageSources().inFire(), 1);
        assertNear(helper, 4, amountOf(pig, DevShields.FIRE_WARD), "fire ward did not absorb fire damage");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void refreshNeverWeakensAndCanStrengthen(GameTestHelper helper) {
        Pig pig = spawnPig(helper);
        applyLong(pig, DevShields.WARD, 8);
        hurtIgnoringInvulnerability(pig, pig.damageSources().generic(), 5);
        ShieldAPI.apply(pig, DevShields.WARD, null, 2, 10, AbilityAPI.MIN_LEVEL);
        ShieldInstance weakRefresh = ShieldAPI.getShield(pig, DevShields.WARD, null).orElseThrow();
        assertNear(helper, 3, weakRefresh.getAmount(), "weaker refresh lowered the amount");
        helper.assertTrue(weakRefresh.getRemainingTicks() > 10, "shorter refresh shortened the duration");
        ShieldAPI.apply(pig, DevShields.WARD, null, 10, 10, AbilityAPI.MIN_LEVEL);
        ShieldInstance strongRefresh = ShieldAPI.getShield(pig, DevShields.WARD, null).orElseThrow();
        assertNear(helper, 10, strongRefresh.getAmount(), "stronger refresh did not raise the amount");
        assertNear(helper, 10, strongRefresh.getMaxAmount(), "stronger refresh did not raise the max amount");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void shieldExpiresOnItsOwnThroughEntityTicks(GameTestHelper helper) {
        Pig pig = spawnPig(helper);
        ShieldAPI.apply(pig, DevShields.BULWARK, null, 5, 2, AbilityAPI.MIN_LEVEL);
        helper.succeedWhen(() -> {
            helper.assertTrue(!ShieldAPI.hasShield(pig, DevShields.BULWARK), "shield outlived its duration");
            helper.assertTrue(DevShields.BULWARK_END_REASON_BY_TARGET.get(pig.getUUID()) == ShieldEndReason.EXPIRED,
                    "shield did not end as expired");
        });
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void bypassingDamageSkipsShieldAndDeathEndsIt(GameTestHelper helper) {
        Pig pig = spawnPig(helper);
        float startHealth = pig.getHealth();
        applyLong(pig, DevShields.BULWARK, 100);
        hurtIgnoringInvulnerability(pig, pig.damageSources().fellOutOfWorld(), 3);
        assertNear(helper, 100, amountOf(pig, DevShields.BULWARK), "shield absorbed bypassing damage");
        assertNear(helper, startHealth - 3, pig.getHealth(), "bypassing damage did not reach health");
        pig.kill();
        helper.assertTrue(pig.isDeadOrDying(), "kill did not kill");
        helper.assertTrue(DevShields.BULWARK_END_REASON_BY_TARGET.get(pig.getUUID()) == ShieldEndReason.TARGET_DIED,
                "death did not end the shield as target died");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void soonerExpiringShieldDrainsFirstAtEqualPriority(GameTestHelper helper) {
        Pig pig = spawnPig(helper);
        applyLong(pig, DevShields.WARD, 5);
        ShieldAPI.apply(pig, DevShields.THROWING, null, 5, ShieldAPI.INFINITE_DURATION, AbilityAPI.MIN_LEVEL);
        ShieldAPI.apply(pig, DevShields.FIRE_WARD, null, 5, 20, AbilityAPI.MIN_LEVEL);
        hurtIgnoringInvulnerability(pig, pig.damageSources().inFire(), 2);
        assertNear(helper, 3, amountOf(pig, DevShields.FIRE_WARD), "sooner expiring shield did not drain first");
        assertNear(helper, 5, amountOf(pig, DevShields.WARD), "later expiring shield drained too early");
        assertNear(helper, 5, amountOf(pig, DevShields.THROWING), "infinite shield drained before timed ones");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void shieldDrainsBeforeAbsorptionHearts(GameTestHelper helper) {
        Pig pig = spawnPig(helper);
        pig.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(4);
        pig.setAbsorptionAmount(4);
        assertNear(helper, 4, pig.getAbsorptionAmount(), "test setup could not give absorption hearts");
        applyLong(pig, DevShields.WARD, 4);
        hurtIgnoringInvulnerability(pig, pig.damageSources().generic(), 3);
        assertNear(helper, 1, amountOf(pig, DevShields.WARD), "shield did not take the hit");
        assertNear(helper, 4, pig.getAbsorptionAmount(), "absorption hearts drained before the shield");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void nonFiniteAmountIsRejected(GameTestHelper helper) {
        Pig pig = spawnPig(helper);
        helper.assertTrue(!ShieldAPI.apply(pig, DevShields.WARD, null, Float.POSITIVE_INFINITY, LONG_DURATION_TICKS,
                AbilityAPI.MIN_LEVEL), "infinite amount was accepted");
        helper.assertTrue(!ShieldAPI.apply(pig, DevShields.WARD, null, Float.NaN, LONG_DURATION_TICKS,
                AbilityAPI.MIN_LEVEL), "NaN amount was accepted");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void shieldsMoveToReplacementEntity(GameTestHelper helper) {
        Pig replaced = spawnPig(helper);
        Pig replacement = spawnPig(helper);
        applyLong(replaced, DevShields.WARD, 6);
        ShieldAPI.moveAllToReplacement(replaced, replacement);
        helper.assertTrue(!ShieldAPI.hasShield(replaced, DevShields.WARD), "replaced entity kept its shield");
        assertNear(helper, 6, amountOf(replacement, DevShields.WARD), "replacement did not receive the shield");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void throwingHookDoesNotBreakTheDamageEvent(GameTestHelper helper) {
        Pig pig = spawnPig(helper);
        float startHealth = pig.getHealth();
        applyLong(pig, DevShields.THROWING, 4);
        hurtIgnoringInvulnerability(pig, pig.damageSources().generic(), 6);
        assertNear(helper, startHealth - 2, pig.getHealth(), "throwing hook changed how much damage was absorbed");
        helper.succeed();
    }
}

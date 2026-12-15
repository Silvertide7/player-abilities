package net.silvertide.player_abilities.dev;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Pig;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.mark.MarkAPI;

@GameTestHolder(PlayerAbilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DevMarkGameTests {
    private static final String EMPTY_TEMPLATE = "empty";
    private static final BlockPos TARGET_POSITION = new BlockPos(1, 1, 1);
    private static final int LONG_DURATION_TICKS = 1000;

    private DevMarkGameTests() {
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void plainApplyRefreshesWithoutAddingStacks(GameTestHelper helper) {
        IronGolem target = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, TARGET_POSITION);
        Pig applier = helper.spawnWithNoFreeWill(EntityType.PIG, TARGET_POSITION);
        MarkAPI.applyStacks(target, DevMarks.EXPOSED, applier, LONG_DURATION_TICKS, AbilityAPI.MIN_LEVEL, 2);
        MarkAPI.apply(target, DevMarks.EXPOSED, applier, LONG_DURATION_TICKS, AbilityAPI.MIN_LEVEL);
        helper.assertTrue(MarkAPI.getStacks(target, DevMarks.EXPOSED, applier) == 2, "plain apply changed the stack count");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void sharedMarkIsConsumedAtMaxStacksAcrossAppliers(GameTestHelper helper) {
        IronGolem target = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, TARGET_POSITION);
        Pig firstApplier = helper.spawnWithNoFreeWill(EntityType.PIG, TARGET_POSITION);
        Pig secondApplier = helper.spawnWithNoFreeWill(EntityType.PIG, TARGET_POSITION);
        float healthBeforeConsume = target.getHealth();
        MarkAPI.applyStacks(target, DevMarks.EXPOSED, firstApplier, LONG_DURATION_TICKS, AbilityAPI.MIN_LEVEL, 1);
        MarkAPI.applyStacks(target, DevMarks.EXPOSED, secondApplier, LONG_DURATION_TICKS, AbilityAPI.MIN_LEVEL, 1);
        helper.assertTrue(MarkAPI.getStacks(target, DevMarks.EXPOSED, firstApplier) == 2, "appliers did not share one stack count");
        helper.assertTrue(MarkAPI.addStacks(target, DevMarks.EXPOSED, firstApplier, 1), "addStacks found no mark");
        helper.assertTrue(!MarkAPI.hasMark(target, DevMarks.EXPOSED), "mark was not consumed at max stacks");
        helper.assertTrue(target.getHealth() < healthBeforeConsume, "consume dealt no damage");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void stacksDecayOneAtATimeAfterDurationRunsOut(GameTestHelper helper) {
        IronGolem target = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, TARGET_POSITION);
        Pig applier = helper.spawnWithNoFreeWill(EntityType.PIG, TARGET_POSITION);
        MarkAPI.applyStacks(target, DevMarks.EXPOSED, applier, 5, AbilityAPI.MIN_LEVEL, 2);
        helper.runAfterDelay(15, () -> helper.assertTrue(
                MarkAPI.getStacks(target, DevMarks.EXPOSED, applier) == 1, "first stack did not decay on its own"));
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(!MarkAPI.hasMark(target, DevMarks.EXPOSED), "mark outlived its last stack");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void targetLimitEndsOldestMarkOfSameApplier(GameTestHelper helper) {
        IronGolem firstTarget = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, TARGET_POSITION);
        IronGolem secondTarget = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, TARGET_POSITION);
        Pig applier = helper.spawnWithNoFreeWill(EntityType.PIG, TARGET_POSITION);
        Pig otherApplier = helper.spawnWithNoFreeWill(EntityType.PIG, TARGET_POSITION);
        MarkAPI.apply(firstTarget, DevMarks.HUNTERS_MARK, applier, LONG_DURATION_TICKS, AbilityAPI.MIN_LEVEL);
        MarkAPI.apply(firstTarget, DevMarks.HUNTERS_MARK, otherApplier, LONG_DURATION_TICKS, AbilityAPI.MIN_LEVEL);
        MarkAPI.apply(secondTarget, DevMarks.HUNTERS_MARK, applier, LONG_DURATION_TICKS, AbilityAPI.MIN_LEVEL);
        helper.assertTrue(!MarkAPI.hasMark(firstTarget, DevMarks.HUNTERS_MARK, applier), "oldest target kept the mark");
        helper.assertTrue(MarkAPI.hasMark(firstTarget, DevMarks.HUNTERS_MARK, otherApplier), "another applier's mark was removed");
        helper.assertTrue(MarkAPI.hasMark(secondTarget, DevMarks.HUNTERS_MARK, applier), "new target was not marked");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void markedForDeathDealsStoredDamageFractionOnExpiry(GameTestHelper helper) {
        IronGolem target = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, TARGET_POSITION);
        Pig applier = helper.spawnWithNoFreeWill(EntityType.PIG, TARGET_POSITION);
        float healthBeforeDamage = target.getHealth();
        MarkAPI.apply(target, DevMarks.MARKED_FOR_DEATH, applier, 10, AbilityAPI.MIN_LEVEL);
        target.hurt(target.damageSources().magic(), 10f);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(!MarkAPI.hasMark(target, DevMarks.MARKED_FOR_DEATH), "mark did not expire");
            helper.assertTrue(Math.abs(healthBeforeDamage - 13f - target.getHealth()) < 0.01f,
                    "expected 10 damage plus a 3 damage burst, health is " + target.getHealth());
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void deathEndsMarksAndSpreadsMarkedForDeath(GameTestHelper helper) {
        IronGolem target = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, TARGET_POSITION);
        var nearbyMonster = helper.spawnWithNoFreeWill(EntityType.WITHER_SKELETON, TARGET_POSITION);
        Pig applier = helper.spawnWithNoFreeWill(EntityType.PIG, TARGET_POSITION);
        MarkAPI.apply(target, DevMarks.MARKED_FOR_DEATH, applier, LONG_DURATION_TICKS, AbilityAPI.MIN_LEVEL);
        target.hurt(target.damageSources().magic(), 1000f);
        helper.assertTrue(MarkAPI.getMarks(target).isEmpty(), "dead target kept its marks");
        helper.assertTrue(MarkAPI.hasMark(nearbyMonster, DevMarks.MARKED_FOR_DEATH, applier), "mark did not spread on death");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void throwingMarkHooksAreSkippedAndDamageIsLeftUnchanged(GameTestHelper helper) {
        IronGolem target = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, TARGET_POSITION);
        Pig applier = helper.spawnWithNoFreeWill(EntityType.PIG, TARGET_POSITION);
        helper.assertTrue(MarkAPI.apply(target, DevMarks.THROWING, applier, LONG_DURATION_TICKS, AbilityAPI.MIN_LEVEL),
                "a throwing onApplied stopped the mark being applied");
        MarkAPI.serverTick(target);
        float healthBeforeHit = target.getHealth();
        float hitDamage = 4f;
        target.hurt(helper.getLevel().damageSources().generic(), hitDamage);
        helper.assertTrue(Math.abs(healthBeforeHit - target.getHealth() - hitDamage) < 1.0e-4f,
                "a throwing modifyIncomingDamage changed the damage");
        helper.assertTrue(MarkAPI.remove(target, DevMarks.THROWING, applier), "a mark with throwing hooks could not be removed");
        helper.assertTrue(!MarkAPI.hasMark(target, DevMarks.THROWING), "a throwing onEnded kept the mark");
        helper.succeed();
    }
}

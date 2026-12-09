package net.silvertide.player_abilities.dev;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.aura.AuraAPI;
import net.silvertide.player_abilities.api.aura.AuraInstance;

import java.util.Set;
import java.util.UUID;

@GameTestHolder(PlayerAbilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DevAuraGameTests {
    private static final String EMPTY_TEMPLATE = "empty";
    private static final BlockPos CENTER_POSITION = new BlockPos(1, 1, 1);

    private DevAuraGameTests() {
    }

    private static ServerPlayer spawnOwnerAtCenter(GameTestHelper helper) {
        ServerPlayer owner = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "aura_test_owner"));
        Vec3 center = helper.absoluteVec(Vec3.atBottomCenterOf(CENTER_POSITION));
        owner.moveTo(center.x, center.y, center.z);
        return owner;
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void hostileAuraAffectsOnlyHostilesAndGrantsItsEffect(GameTestHelper helper) {
        ServerPlayer owner = spawnOwnerAtCenter(helper);
        Husk hostile = helper.spawnWithNoFreeWill(EntityType.HUSK, CENTER_POSITION);
        Pig nonHostile = helper.spawnWithNoFreeWill(EntityType.PIG, CENTER_POSITION);
        AuraAPI.start(owner, DevAuras.DREAD, AuraAPI.INFINITE_DURATION, AbilityAPI.MIN_LEVEL);
        AuraAPI.serverTick(owner);
        AuraInstance dread = AuraAPI.getAura(owner, DevAuras.DREAD).orElseThrow();
        helper.assertTrue(dread.getAffectedEntities().contains(hostile), "hostile in range was not affected");
        helper.assertTrue(!dread.getAffectedEntities().contains(nonHostile), "non hostile was affected by a hostile aura");
        helper.assertTrue(!dread.getAffectedEntities().contains(owner), "owner was affected by an aura that excludes them");
        helper.assertTrue(hostile.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "aura effect was not granted");
        AuraAPI.stop(owner, DevAuras.DREAD);
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void nonHostileAuraAffectsOwnerAndSkipsHostiles(GameTestHelper helper) {
        ServerPlayer owner = spawnOwnerAtCenter(helper);
        Husk hostile = helper.spawnWithNoFreeWill(EntityType.HUSK, CENTER_POSITION);
        AuraAPI.start(owner, DevAuras.RALLYING, AuraAPI.INFINITE_DURATION, AbilityAPI.MIN_LEVEL);
        AuraAPI.serverTick(owner);
        AuraInstance rallying = AuraAPI.getAura(owner, DevAuras.RALLYING).orElseThrow();
        helper.assertTrue(rallying.getAffectedEntities().contains(owner), "owner was not affected by their own aura");
        helper.assertTrue(!rallying.getAffectedEntities().contains(hostile), "hostile was affected by a non hostile aura");
        helper.assertTrue(owner.hasEffect(MobEffects.MOVEMENT_SPEED), "aura effect was not granted to the owner");
        AuraAPI.stop(owner, DevAuras.RALLYING);
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void entityThatMovesOutOfRangeLeavesTheAura(GameTestHelper helper) {
        ServerPlayer owner = spawnOwnerAtCenter(helper);
        Husk hostile = helper.spawnWithNoFreeWill(EntityType.HUSK, CENTER_POSITION);
        AuraAPI.start(owner, DevAuras.DREAD, AuraAPI.INFINITE_DURATION, AbilityAPI.MIN_LEVEL);
        AuraAPI.serverTick(owner);
        AuraInstance dread = AuraAPI.getAura(owner, DevAuras.DREAD).orElseThrow();
        helper.assertTrue(dread.getAffectedEntities().contains(hostile), "hostile in range was not affected");
        hostile.moveTo(hostile.getX() + 50, hostile.getY(), hostile.getZ());
        for (int tick = 0; tick < DevAuras.DREAD.getPulseIntervalTicks(); tick++) {
            AuraAPI.serverTick(owner);
        }
        helper.assertTrue(!dread.getAffectedEntities().contains(hostile), "hostile out of range stayed affected");
        AuraAPI.stop(owner, DevAuras.DREAD);
        hostile.discard();
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void timedAuraExpiresAndReleasesAffectedEntities(GameTestHelper helper) {
        ServerPlayer owner = spawnOwnerAtCenter(helper);
        Husk hostile = helper.spawnWithNoFreeWill(EntityType.HUSK, CENTER_POSITION);
        AuraAPI.start(owner, DevAuras.DREAD, 3, AbilityAPI.MIN_LEVEL);
        AuraAPI.serverTick(owner);
        AuraInstance dread = AuraAPI.getAura(owner, DevAuras.DREAD).orElseThrow();
        helper.assertTrue(dread.getAffectedEntities().contains(hostile), "aura did not affect the hostile before expiring");
        AuraAPI.serverTick(owner);
        AuraAPI.serverTick(owner);
        helper.assertTrue(!AuraAPI.hasAura(owner, DevAuras.DREAD), "timed aura did not expire");
        helper.assertTrue(dread.getAffectedEntities().isEmpty(), "expired aura kept its affected entities");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void restartingAnAuraNeverShortensIt(GameTestHelper helper) {
        ServerPlayer owner = spawnOwnerAtCenter(helper);
        AuraAPI.start(owner, DevAuras.DREAD, 100, 2);
        AuraAPI.start(owner, DevAuras.DREAD, 10, 1);
        AuraInstance dread = AuraAPI.getAura(owner, DevAuras.DREAD).orElseThrow();
        helper.assertTrue(dread.getRemainingTicks() == 100, "restarting with a shorter duration shortened the aura");
        helper.assertTrue(dread.getLevel() == 2, "restarting at a lower level weakened the aura");
        AuraAPI.start(owner, DevAuras.DREAD, AuraAPI.INFINITE_DURATION, 3);
        helper.assertTrue(dread.isInfinite() && dread.getLevel() == 3, "restarting stronger and longer was ignored");
        AuraAPI.start(owner, DevAuras.DREAD, 50, 1);
        helper.assertTrue(dread.isInfinite(), "restarting with a finite duration shortened an infinite aura");
        AuraAPI.stop(owner, DevAuras.DREAD);
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void auraRefreshedOnItsExpiryTickKeepsRunning(GameTestHelper helper) {
        ServerPlayer owner = spawnOwnerAtCenter(helper);
        AuraAPI.start(owner, DevAuras.SELF_REFRESHING, 1, AbilityAPI.MIN_LEVEL);
        AuraAPI.serverTick(owner);
        helper.assertTrue(AuraAPI.hasAura(owner, DevAuras.SELF_REFRESHING),
                "aura refreshed from its own pulse on its expiry tick still expired");
        AuraAPI.stop(owner, DevAuras.SELF_REFRESHING);
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void auraWhoseHooksThrowStillEndsCleanly(GameTestHelper helper) {
        ServerPlayer owner = spawnOwnerAtCenter(helper);
        helper.spawnWithNoFreeWill(EntityType.HUSK, CENTER_POSITION);
        AuraAPI.start(owner, DevAuras.THROWING, AuraAPI.INFINITE_DURATION, AbilityAPI.MIN_LEVEL);
        AuraInstance throwing = AuraAPI.getAura(owner, DevAuras.THROWING).orElseThrow();
        AuraAPI.serverTick(owner);
        helper.assertTrue(!throwing.getAffectedEntities().isEmpty(), "throwing enter hook stopped the entity entering");
        helper.assertTrue(AuraAPI.stop(owner, DevAuras.THROWING), "aura with throwing hooks could not be stopped");
        helper.assertTrue(throwing.getAffectedEntities().isEmpty(), "throwing leave hook left entities affected");
        helper.assertTrue(!AuraAPI.hasAura(owner, DevAuras.THROWING), "aura with throwing hooks did not end");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void everyEnteredEntityLeavesExactlyOnceWhenTheAuraIsStopped(GameTestHelper helper) {
        ServerPlayer owner = spawnOwnerAtCenter(helper);
        Husk firstEntity = helper.spawnWithNoFreeWill(EntityType.HUSK, CENTER_POSITION);
        Pig secondEntity = helper.spawnWithNoFreeWill(EntityType.PIG, CENTER_POSITION);
        AuraAPI.start(owner, DevAuras.ENTER_LEAVE_RECORDING, AuraAPI.INFINITE_DURATION, AbilityAPI.MIN_LEVEL);
        AuraInstance recording = AuraAPI.getAura(owner, DevAuras.ENTER_LEAVE_RECORDING).orElseThrow();
        for (int tick = 0; tick <= DevAuras.ENTER_LEAVE_RECORDING.getPulseIntervalTicks(); tick++) {
            AuraAPI.serverTick(owner);
        }
        EnterLeaveRecordingAura.EnterLeaveLog log = EnterLeaveRecordingAura.logOf(recording);
        boolean eachEnteredOnce = log.entered().size() == 2
                && Set.copyOf(log.entered()).equals(Set.of(firstEntity, secondEntity));
        helper.assertTrue(eachEnteredOnce, "entities did not each enter once across two pulses");
        helper.assertTrue(log.left().isEmpty(), "an entity left while still in range");
        AuraAPI.stop(owner, DevAuras.ENTER_LEAVE_RECORDING);
        helper.assertTrue(log.left().equals(log.entered()), "stopping did not make each entered entity leave once");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void auraStoppedFromItsOwnEnterHookOnlyLeavesEntitiesThatEntered(GameTestHelper helper) {
        ServerPlayer owner = spawnOwnerAtCenter(helper);
        helper.spawnWithNoFreeWill(EntityType.HUSK, CENTER_POSITION);
        helper.spawnWithNoFreeWill(EntityType.PIG, CENTER_POSITION);
        AuraAPI.start(owner, DevAuras.SELF_STOPPING_ENTER_LEAVE_RECORDING, AuraAPI.INFINITE_DURATION, AbilityAPI.MIN_LEVEL);
        AuraInstance recording = AuraAPI.getAura(owner, DevAuras.SELF_STOPPING_ENTER_LEAVE_RECORDING).orElseThrow();
        AuraAPI.serverTick(owner);
        EnterLeaveRecordingAura.EnterLeaveLog log = EnterLeaveRecordingAura.logOf(recording);
        helper.assertTrue(!AuraAPI.hasAura(owner, DevAuras.SELF_STOPPING_ENTER_LEAVE_RECORDING), "aura did not stop itself");
        helper.assertTrue(log.entered().size() == 1, "an entity entered after the aura stopped itself");
        helper.assertTrue(log.left().equals(log.entered()), "enter and leave were not paired");
        helper.succeed();
    }
}

package net.silvertide.player_abilities.dev;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.AbilityResourceColors;
import net.silvertide.player_abilities.api.PlayerTriggers;
import net.silvertide.player_abilities.api.ResourceBarSegment;
import net.silvertide.player_abilities.api.event.AbilityLevelChangedEvent;
import net.silvertide.player_abilities.api.mark.MarkAPI;
import net.silvertide.player_abilities.api.mark.MarkInstance;
import net.silvertide.player_abilities.api.mark.event.MarkApplyEvent;
import net.silvertide.player_abilities.api.shield.ShieldAPI;
import net.silvertide.player_abilities.api.shield.ShieldInstance;
import net.silvertide.player_abilities.api.shield.event.ShieldApplyEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder(PlayerAbilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DevApiHookGameTests {
    private static final String EMPTY_TEMPLATE = "empty";
    private static final BlockPos TARGET_POSITION = new BlockPos(1, 2, 1);
    private static final ResourceLocation FIRST_SOURCE =
            ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "api_hook_first_source");
    private static final ResourceLocation SECOND_SOURCE =
            ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "api_hook_second_source");
    private static final int REQUESTED_DURATION_TICKS = 100;

    private DevApiHookGameTests() {
    }

    private static RecordingTriggerAbility recordingTrigger() {
        return (RecordingTriggerAbility) AbilityRegistry.ABILITIES.get(
                ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "recording_trigger"));
    }

    private static ServerPlayer newPlayer(GameTestHelper helper) {
        return FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "api_hook_test_player"));
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void onTriggerReceivesTheTriggerContext(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        RecordingTriggerAbility recordingTrigger = recordingTrigger();
        AbilityAPI.grant(player, FIRST_SOURCE, recordingTrigger);
        float fallDistance = 7.5f;
        helper.assertTrue(AbilityAPI.fireTrigger(PlayerTriggers.FALL, player, fallDistance), "the trigger did not fire");
        helper.assertTrue(Float.valueOf(fallDistance).equals(recordingTrigger.lastFallDistance(player)),
                "onTrigger got " + recordingTrigger.lastFallDistance(player) + " instead of the fall distance");
        helper.assertTrue(AbilityAPI.trigger(player, recordingTrigger), "a direct trigger was refused");
        helper.assertTrue(recordingTrigger.lastFallDistance(player) == null, "a direct trigger passed a context");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void everyEffectiveLevelChangeCallsTheHookAndPostsTheEvent(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        RecordingTriggerAbility recordingTrigger = recordingTrigger();
        List<RecordingTriggerAbility.LevelChange> postedChanges = new ArrayList<>();
        Consumer<AbilityLevelChangedEvent> recordPostedChange = event -> {
            if (event.getEntity() == player) {
                postedChanges.add(new RecordingTriggerAbility.LevelChange(event.getOldLevel(), event.getNewLevel()));
            }
        };
        NeoForge.EVENT_BUS.addListener(recordPostedChange);
        try {
            AbilityAPI.grant(player, FIRST_SOURCE, recordingTrigger, 1);
            AbilityAPI.grant(player, SECOND_SOURCE, recordingTrigger, RecordingTriggerAbility.MAX_LEVEL);
            AbilityAPI.grant(player, FIRST_SOURCE, recordingTrigger, 2);
            AbilityAPI.revoke(player, SECOND_SOURCE, recordingTrigger);
            AbilityAPI.revoke(player, FIRST_SOURCE, recordingTrigger);
        } finally {
            NeoForge.EVENT_BUS.unregister(recordPostedChange);
        }
        List<RecordingTriggerAbility.LevelChange> expected = List.of(
                new RecordingTriggerAbility.LevelChange(0, 1),
                new RecordingTriggerAbility.LevelChange(1, RecordingTriggerAbility.MAX_LEVEL),
                new RecordingTriggerAbility.LevelChange(RecordingTriggerAbility.MAX_LEVEL, 2),
                new RecordingTriggerAbility.LevelChange(2, 0));
        helper.assertTrue(recordingTrigger.levelChanges(player).equals(expected),
                "onLevelChanged saw " + recordingTrigger.levelChanges(player));
        helper.assertTrue(postedChanges.equals(expected), "AbilityLevelChangedEvent saw " + postedChanges);
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void reloadThatRaisesTheMaxLevelAnnouncesTheNewLevel(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        RecordingTriggerAbility recordingTrigger = recordingTrigger();
        AbilityAPI.grant(player, FIRST_SOURCE, recordingTrigger, RecordingTriggerAbility.MAX_LEVEL);
        AbilityAPI.applyReloadedConfig(player, Set.of(), Set.of(), Map.of(recordingTrigger, 1));
        AbilityAPI.applyReloadedConfig(player, Set.of(), Set.of(), Map.of(recordingTrigger, RecordingTriggerAbility.MAX_LEVEL));
        List<RecordingTriggerAbility.LevelChange> expected = List.of(
                new RecordingTriggerAbility.LevelChange(0, RecordingTriggerAbility.MAX_LEVEL),
                new RecordingTriggerAbility.LevelChange(1, RecordingTriggerAbility.MAX_LEVEL));
        helper.assertTrue(recordingTrigger.levelChanges(player).equals(expected),
                "reload level changes were " + recordingTrigger.levelChanges(player));
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void applyEventsCanChangeDurationLevelAndAmount(GameTestHelper helper) {
        IronGolem target = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, TARGET_POSITION);
        List<Boolean> markRefreshFlags = new ArrayList<>();
        Consumer<MarkApplyEvent> halveMarkDurationAndRaiseLevel = event -> {
            if (event.getEntity() == target) {
                markRefreshFlags.add(event.isRefresh());
                event.setDurationTicks(event.getDurationTicks() / 2);
                event.setLevel(event.getLevel() + 1);
            }
        };
        Consumer<ShieldApplyEvent> doubleShieldAmount = event -> {
            if (event.getEntity() == target) {
                event.setAmount(event.getAmount() * 2);
            }
        };
        Consumer<MarkApplyEvent> zeroDuration = event -> {
            if (event.getEntity() == target && event.getMark() == DevMarks.EXPOSED) {
                event.setDurationTicks(0);
            }
        };
        NeoForge.EVENT_BUS.addListener(halveMarkDurationAndRaiseLevel);
        NeoForge.EVENT_BUS.addListener(doubleShieldAmount);
        NeoForge.EVENT_BUS.addListener(zeroDuration);
        try {
            MarkAPI.apply(target, DevMarks.HUNTERS_MARK, null, REQUESTED_DURATION_TICKS, AbilityAPI.MIN_LEVEL);
            MarkAPI.apply(target, DevMarks.HUNTERS_MARK, null, REQUESTED_DURATION_TICKS, AbilityAPI.MIN_LEVEL);
            ShieldAPI.apply(target, DevShields.WARD, null, 3f, REQUESTED_DURATION_TICKS, AbilityAPI.MIN_LEVEL);
            helper.assertTrue(!MarkAPI.apply(target, DevMarks.EXPOSED, null, REQUESTED_DURATION_TICKS,
                    AbilityAPI.MIN_LEVEL), "a listener setting an invalid duration did not stop the apply");
        } finally {
            NeoForge.EVENT_BUS.unregister(halveMarkDurationAndRaiseLevel);
            NeoForge.EVENT_BUS.unregister(doubleShieldAmount);
            NeoForge.EVENT_BUS.unregister(zeroDuration);
        }
        MarkInstance huntersMark = MarkAPI.getMark(target, DevMarks.HUNTERS_MARK, null).orElseThrow();
        helper.assertTrue(huntersMark.getRemainingTicks() == REQUESTED_DURATION_TICKS / 2,
                "mark duration was " + huntersMark.getRemainingTicks() + ", not the halved duration");
        helper.assertTrue(huntersMark.getLevel() == AbilityAPI.MIN_LEVEL + 1, "the listener's level was not used");
        helper.assertTrue(markRefreshFlags.equals(List.of(false, true, false)), "isRefresh was " + markRefreshFlags);
        float shieldAmount = ShieldAPI.getShield(target, DevShields.WARD, null).map(ShieldInstance::getAmount).orElse(0f);
        helper.assertTrue(shieldAmount == 6f, "shield amount was " + shieldAmount + ", not the doubled amount");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void resourceColoursWithoutAlphaAreRefused(GameTestHelper helper) {
        helper.assertTrue(throwsIllegalArgument(() -> new AbilityResourceColors(0xFF000000, 0x40C0FF, 0xFFFFFFFF)),
                "an RGB fill colour was accepted");
        helper.assertTrue(throwsIllegalArgument(() -> new ResourceBarSegment(0xFF4040, 10)),
                "an RGB segment colour was accepted");
        new AbilityResourceColors(0xFF000000, 0xFF40C0FF, 0x01FFFFFF);
        helper.succeed();
    }

    private static boolean throwsIllegalArgument(Runnable construction) {
        try {
            construction.run();
            return false;
        } catch (IllegalArgumentException expected) {
            return true;
        }
    }
}

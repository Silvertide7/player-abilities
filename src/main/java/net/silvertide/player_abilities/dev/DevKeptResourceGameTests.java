package net.silvertide.player_abilities.dev;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.AbilityResourceColors;
import net.silvertide.player_abilities.api.AbilityResourcePersistence;
import net.silvertide.player_abilities.api.PassiveAbility;
import net.silvertide.player_abilities.api.ResourceBarSegment;
import net.silvertide.player_abilities.config.AbilityConfig;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.AbilityData;
import net.silvertide.player_abilities.data.AbilityResourceState;
import net.silvertide.player_abilities.network.SyncResourcePayload;
import net.silvertide.player_abilities.resource.AbilityResources;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@GameTestHolder(PlayerAbilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DevKeptResourceGameTests {
    private static final String EMPTY_TEMPLATE = "empty";
    private static final ResourceLocation TEST_GRANT_SOURCE =
            ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "kept_resource_test");
    private static final int SPOILS_VALUE = 700;
    private static final int BOUNTY_VALUE = 5;
    private static final int TEMPO_VALUE = 3;
    private static final int BOUNTY_MAX = 10;
    private static final int SPOILS_MAX = 1000;
    private static final ResourceBarSegment BLUE_SEGMENT = new ResourceBarSegment(0xFF4060FF, 200);
    private static final ResourceBarSegment YELLOW_SEGMENT = new ResourceBarSegment(0xFFFFD040, 300);
    private static final int IDLE_TICKS_BEFORE_HIDING = 5;
    private static final int TICKS_LONG_ENOUGH_TO_FADE_EITHER_WAY = 20;
    private static final int TICKS_LONG_ENOUGH_FOR_AN_EMPTY_BAR_TO_GO_WITH_HIDING_OFF = 300;
    private static final AbilityResourceColors ANY_COLORS = new AbilityResourceColors(0xFF000000, 0xFFFFFFFF, 0xFFFFFFFF);

    private DevKeptResourceGameTests() {
    }

    private static Ability devAbility(String path) {
        return AbilityRegistry.ABILITIES.get(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, path));
    }

    private static ServerPlayer playerHoldingSpoilsBountyAndTempo(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "kept_resource_test_player"));
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, devAbility("spoils"));
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, devAbility("bounty"));
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, devAbility("tempo"));
        AbilityAPI.setResourceValue(player, devAbility("spoils"), SPOILS_VALUE);
        AbilityAPI.setResourceValue(player, devAbility("bounty"), BOUNTY_VALUE);
        AbilityAPI.setResourceValue(player, devAbility("tempo"), TEMPO_VALUE);
        return player;
    }

    private static void assertValues(GameTestHelper helper, ServerPlayer player, int spoils, int bounty, int tempo,
                                     String context) {
        String actual = AbilityAPI.getResourceValue(player, devAbility("spoils")) + "/"
                + AbilityAPI.getResourceValue(player, devAbility("bounty")) + "/"
                + AbilityAPI.getResourceValue(player, devAbility("tempo"));
        String expected = spoils + "/" + bounty + "/" + tempo;
        helper.assertTrue(actual.equals(expected),
                context + ": expected spoils/bounty/tempo " + expected + ", got " + actual);
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void keptResourcesSurviveSaveAndLoadAndStillWorkAfterwards(GameTestHelper helper) {
        ServerPlayer player = playerHoldingSpoilsBountyAndTempo(helper);
        Tag saved = AbilityData.CODEC.encodeStart(NbtOps.INSTANCE, player.getData(AbilityAttachments.ABILITY_DATA))
                .getOrThrow();
        player.setData(AbilityAttachments.ABILITY_DATA, AbilityData.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
        AbilityResources.restoreKeptAfterLoad(player);
        assertValues(helper, player, SPOILS_VALUE, BOUNTY_VALUE, 0, "after save and load");
        AbilityAPI.addResourceValue(player, devAbility("spoils"), 1);
        AbilityAPI.addResourceValue(player, devAbility("bounty"), 100);
        assertValues(helper, player, SPOILS_VALUE + 1, BOUNTY_MAX, 0, "after gaining on loaded resources");
        Tag savedAgain = AbilityData.CODEC.encodeStart(NbtOps.INSTANCE, player.getData(AbilityAttachments.ABILITY_DATA))
                .getOrThrow();
        player.setData(AbilityAttachments.ABILITY_DATA,
                AbilityData.CODEC.parse(NbtOps.INSTANCE, savedAgain).getOrThrow());
        AbilityResources.restoreKeptAfterLoad(player);
        assertValues(helper, player, SPOILS_VALUE + 1, BOUNTY_MAX, 0, "after a second save and load");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void switchingAPassiveOffKeepsAKeptResourceAndClearsOthers(GameTestHelper helper) {
        ServerPlayer player = playerHoldingSpoilsBountyAndTempo(helper);
        AbilityAPI.setPassiveEnabled(player, (PassiveAbility) devAbility("spoils"), false);
        AbilityAPI.setPassiveEnabled(player, (PassiveAbility) devAbility("tempo"), false);
        assertValues(helper, player, SPOILS_VALUE, BOUNTY_VALUE, 0, "after switching spoils and tempo off");
        AbilityAPI.addResourceValue(player, devAbility("spoils"), 1);
        AbilityAPI.addResourceValue(player, devAbility("tempo"), 1);
        assertValues(helper, player, SPOILS_VALUE + 1, BOUNTY_VALUE, 0, "after adding while switched off");
        AbilityAPI.setPassiveEnabled(player, (PassiveAbility) devAbility("spoils"), true);
        assertValues(helper, player, SPOILS_VALUE + 1, BOUNTY_VALUE, 0, "after switching spoils back on");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void logoutAndDeathClearOnlyWhatTheyShould(GameTestHelper helper) {
        ServerPlayer player = playerHoldingSpoilsBountyAndTempo(helper);
        AbilityResources.clearAllLostOnLogout(player);
        assertValues(helper, player, SPOILS_VALUE, BOUNTY_VALUE, 0, "after logout");
        AbilityResources.clearAllLostOnDeath(player);
        assertValues(helper, player, SPOILS_VALUE, 0, 0, "after death");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void restoringAKeptResourceReportsTheChangeFromZero(GameTestHelper helper) {
        ServerPlayer player = playerHoldingSpoilsBountyAndTempo(helper);
        Tag saved = AbilityData.CODEC.encodeStart(NbtOps.INSTANCE, player.getData(AbilityAttachments.ABILITY_DATA))
                .getOrThrow();
        player.setData(AbilityAttachments.ABILITY_DATA, AbilityData.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
        AbilityResources.restoreKeptAfterLoad(player);
        ResourceLoggingAbility.ResourceChange expected =
                new ResourceLoggingAbility.ResourceChange(player.getUUID(), 0, SPOILS_VALUE);
        ResourceLoggingAbility.ResourceChange actual = ((ResourceLoggingAbility) devAbility("spoils")).getLastChange();
        helper.assertTrue(expected.equals(actual), "restore reported " + actual + " instead of " + expected);
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void switchedOffPassiveLosesItsOwnGrantsFromAKeptResourceUntilSwitchedOn(GameTestHelper helper) {
        ServerPlayer player = playerHoldingSpoilsBountyAndTempo(helper);
        double toughnessWithoutBounty = player.getAttributeBaseValue(Attributes.ARMOR_TOUGHNESS);
        double toughnessWithBounty = toughnessWithoutBounty + DevAbilities.BOUNTY_ARMOR_TOUGHNESS_WHILE_HOLDING_ANY;
        helper.assertTrue(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == toughnessWithBounty,
                "bounty did not grant its armor toughness");
        AbilityAPI.setPassiveEnabled(player, (PassiveAbility) devAbility("bounty"), false);
        helper.assertTrue(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == toughnessWithoutBounty,
                "switched-off bounty kept granting its armor toughness");
        AbilityAPI.setPassiveEnabled(player, (PassiveAbility) devAbility("bounty"), true);
        helper.assertTrue(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == toughnessWithBounty,
                "bounty did not grant its armor toughness again when switched back on");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void replacementWithoutDeathKeepsEveryKeptResource(GameTestHelper helper) {
        ServerPlayer replacedPlayer = playerHoldingSpoilsBountyAndTempo(helper);
        ServerPlayer replacementPlayer = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "kept_resource_test_replacement"));
        Tag copied = AbilityData.CODEC
                .encodeStart(NbtOps.INSTANCE, replacedPlayer.getData(AbilityAttachments.ABILITY_DATA)).getOrThrow();
        replacementPlayer.setData(AbilityAttachments.ABILITY_DATA,
                AbilityData.CODEC.parse(NbtOps.INSTANCE, copied).getOrThrow());
        AbilityResources.clearAllLostWhenPlayerIsReplaced(replacedPlayer, replacementPlayer, false);
        AbilityResources.restoreKeptAfterLoad(replacementPlayer);
        assertValues(helper, replacementPlayer, SPOILS_VALUE, BOUNTY_VALUE, 0, "on the replacement player");
        assertValues(helper, replacedPlayer, SPOILS_VALUE, BOUNTY_VALUE, 0, "left on the replaced player");
        helper.succeed();
    }

    private static List<SyncResourcePayload> resourcePayloadsSentBy(ServerPlayer player, Runnable action) {
        List<SyncResourcePayload> sentPayloads = new ArrayList<>();
        ServerGamePacketListenerImpl silentConnection = player.connection;
        new ServerGamePacketListenerImpl(player.server, new Connection(PacketFlow.SERVERBOUND), player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override
            public void send(Packet<?> packet) {
                if (packet instanceof ClientboundCustomPayloadPacket(SyncResourcePayload resourcePayload)) {
                    sentPayloads.add(resourcePayload);
                }
            }
        };
        action.run();
        player.connection = silentConnection;
        return sentPayloads;
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void showingOnTheHudSendsAnEmptyBarForAKeptResourceAndNothingForOthers(GameTestHelper helper) {
        ServerPlayer player = playerHoldingSpoilsBountyAndTempo(helper);
        AbilityAPI.setResourceValue(player, devAbility("spoils"), 0);
        List<SyncResourcePayload> sentForEmptySpoils =
                resourcePayloadsSentBy(player, () -> AbilityAPI.showResourceOnHud(player, devAbility("spoils")));
        helper.assertTrue(sentForEmptySpoils.size() == 1 && !sentForEmptySpoils.getFirst().isCleared()
                        && sentForEmptySpoils.getFirst().value() == 0 && sentForEmptySpoils.getFirst().maxValue() == SPOILS_MAX,
                "kept resource at 0 did not send one empty bar: " + sentForEmptySpoils);
        List<SyncResourcePayload> sentForBounty =
                resourcePayloadsSentBy(player, () -> AbilityAPI.showResourceOnHud(player, devAbility("bounty")));
        helper.assertTrue(sentForBounty.size() == 1 && sentForBounty.getFirst().value() == BOUNTY_VALUE,
                "kept resource with a value was not resent: " + sentForBounty);
        List<SyncResourcePayload> sentForTempo = resourcePayloadsSentBy(player, () -> {
            AbilityAPI.showResourceOnHud(player, devAbility("tempo"));
            AbilityAPI.setResourceValue(player, devAbility("tempo"), 0);
            AbilityAPI.showResourceOnHud(player, devAbility("tempo"));
        });
        helper.assertTrue(sentForTempo.size() == 1 && sentForTempo.getFirst().isCleared(),
                "resource that is not kept sent more than its clear: " + sentForTempo);
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void barSegmentsAreSentOnChangeOnlyAndUnusableOnesAreDropped(GameTestHelper helper) {
        ServerPlayer player = playerHoldingSpoilsBountyAndTempo(helper);
        Ability spoils = devAbility("spoils");
        ResourceBarSegment emptySegment = new ResourceBarSegment(0xFFFF0000, 0);
        List<SyncResourcePayload> sentWhenSet = resourcePayloadsSentBy(player, () -> AbilityAPI.setResourceBarSegments(
                player, spoils, List.of(BLUE_SEGMENT, emptySegment, YELLOW_SEGMENT)));
        helper.assertTrue(sentWhenSet.size() == 1
                        && sentWhenSet.getFirst().barSegments().equals(List.of(BLUE_SEGMENT, YELLOW_SEGMENT)),
                "setting segments did not send the usable ones once: " + sentWhenSet);
        ByteBuf buffer = Unpooled.buffer();
        SyncResourcePayload.STREAM_CODEC.encode(buffer, sentWhenSet.getFirst());
        helper.assertTrue(SyncResourcePayload.STREAM_CODEC.decode(buffer).equals(sentWhenSet.getFirst()),
                "resource payload with segments did not survive the network codec");
        List<SyncResourcePayload> sentWhenUnchanged = resourcePayloadsSentBy(player,
                () -> AbilityAPI.setResourceBarSegments(player, spoils, List.of(BLUE_SEGMENT, YELLOW_SEGMENT)));
        helper.assertTrue(sentWhenUnchanged.isEmpty(), "unchanged segments were resent: " + sentWhenUnchanged);
        List<ResourceBarSegment> moreSegmentsThanABarTakes = new ArrayList<>(List.of(new ResourceBarSegment(0xFFFF0000, -5)));
        moreSegmentsThanABarTakes.addAll(Collections.nCopies(ResourceBarSegment.MOST_SEGMENTS_PER_BAR + 4, BLUE_SEGMENT));
        List<SyncResourcePayload> sentWhenOverTheLimit = resourcePayloadsSentBy(player,
                () -> AbilityAPI.setResourceBarSegments(player, spoils, moreSegmentsThanABarTakes));
        helper.assertTrue(sentWhenOverTheLimit.size() == 1 && sentWhenOverTheLimit.getFirst().barSegments()
                        .equals(Collections.nCopies(ResourceBarSegment.MOST_SEGMENTS_PER_BAR, BLUE_SEGMENT)),
                "a negative amount or too many segments were not dropped: " + sentWhenOverTheLimit);
        List<SyncResourcePayload> sentWhenRemoved =
                resourcePayloadsSentBy(player, () -> AbilityAPI.setResourceBarSegments(player, spoils, List.of()));
        helper.assertTrue(sentWhenRemoved.size() == 1 && sentWhenRemoved.getFirst().barSegments().isEmpty(),
                "removing segments did not send a bar without them: " + sentWhenRemoved);
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void barSegmentsNeedAValueAndAreClearedWithIt(GameTestHelper helper) {
        ServerPlayer player = playerHoldingSpoilsBountyAndTempo(helper);
        Ability spoils = devAbility("spoils");
        helper.assertTrue(AbilityAPI.setResourceBarSegments(player, spoils, List.of(BLUE_SEGMENT)),
                "segments were refused for a resource holding a value");
        List<SyncResourcePayload> sentWhenSpent =
                resourcePayloadsSentBy(player, () -> AbilityAPI.addResourceValue(player, spoils, -1));
        helper.assertTrue(sentWhenSpent.size() == 1 && sentWhenSpent.getFirst().barSegments().equals(List.of(BLUE_SEGMENT)),
                "segments did not stay through a value change: " + sentWhenSpent);
        AbilityAPI.setResourceValue(player, spoils, 0);
        helper.assertFalse(AbilityAPI.setResourceBarSegments(player, spoils, List.of(BLUE_SEGMENT)),
                "segments were accepted for a resource at 0");
        List<SyncResourcePayload> sentWhenRefilled =
                resourcePayloadsSentBy(player, () -> AbilityAPI.setResourceValue(player, spoils, SPOILS_VALUE));
        helper.assertTrue(sentWhenRefilled.size() == 1 && sentWhenRefilled.getFirst().barSegments().isEmpty(),
                "segments outlived the resource being emptied: " + sentWhenRefilled);
        helper.succeed();
    }

    private static CompoundTag savedWithKeptEntry(ServerPlayer player, String abilityPath, int value) {
        CompoundTag saved = (CompoundTag) AbilityData.CODEC
                .encodeStart(NbtOps.INSTANCE, player.getData(AbilityAttachments.ABILITY_DATA)).getOrThrow();
        CompoundTag keptEntry = new CompoundTag();
        keptEntry.putInt("value", value);
        keptEntry.putInt("level", AbilityAPI.MIN_LEVEL);
        CompoundTag keptResources = saved.getCompound("kept_resources");
        keptResources.put(devAbility(abilityPath).getId().toString(), keptEntry);
        saved.put("kept_resources", keptResources);
        return saved;
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void savedResourceThatIsNotKeptIsDroppedOnLoad(GameTestHelper helper) {
        ServerPlayer player = playerHoldingSpoilsBountyAndTempo(helper);
        CompoundTag saved = savedWithKeptEntry(player, "tempo", TEMPO_VALUE);
        AbilityData loaded = AbilityData.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(loaded.getResourceValue(devAbility("tempo")) == TEMPO_VALUE, "saved entry was not loaded");
        player.setData(AbilityAttachments.ABILITY_DATA, loaded);
        AbilityResources.restoreKeptAfterLoad(player);
        assertValues(helper, player, SPOILS_VALUE, BOUNTY_VALUE, 0, "after loading a save with a resource not kept");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void savedValueAboveTheMaxIsClampedOnTheFirstTickAfterLoad(GameTestHelper helper) {
        ServerPlayer player = playerHoldingSpoilsBountyAndTempo(helper);
        player.setData(AbilityAttachments.ABILITY_DATA, AbilityData.CODEC
                .parse(NbtOps.INSTANCE, savedWithKeptEntry(player, "bounty", BOUNTY_MAX + 5)).getOrThrow());
        AbilityResources.restoreKeptAfterLoad(player);
        tick(player);
        assertValues(helper, player, SPOILS_VALUE, BOUNTY_MAX, 0, "after loading a value above the max");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void savedValueAboveTheMaxIsKeptWhenTheMaxValueHookOnlyCatchesUpAfterLoad(GameTestHelper helper) {
        ServerPlayer player = playerHoldingAFullReserve(helper);
        PassiveAbility expansion = (PassiveAbility) devAbility("reserve_expansion");
        int expandedMaxValue = ReserveAbility.MAX_VALUE + ReserveAbility.MAX_VALUE_GAINED_FROM_EXPANSION;
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, expansion);
        AbilityAPI.setResourceValue(player, devAbility("reserve"), expandedMaxValue);
        Tag saved = AbilityData.CODEC.encodeStart(NbtOps.INSTANCE, player.getData(AbilityAttachments.ABILITY_DATA))
                .getOrThrow();
        AbilityData loaded = AbilityData.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        loaded.removeGrant(TEST_GRANT_SOURCE, expansion);
        player.setData(AbilityAttachments.ABILITY_DATA, loaded);
        AbilityResources.restoreKeptAfterLoad(player);
        helper.assertTrue(AbilityAPI.getResourceValue(player, devAbility("reserve")) == expandedMaxValue,
                "the saved value was clamped on load, before the hook could see what raises the max");
        helper.assertTrue(AbilityAPI.addResourceValue(player, devAbility("reserve"), 1) == expandedMaxValue,
                "a gain before the first tick clamped the saved value to the max the hook reported too early");
        loaded.setGrant(TEST_GRANT_SOURCE, expansion, AbilityAPI.MIN_LEVEL);
        tick(player);
        helper.assertTrue(AbilityAPI.getResourceValue(player, devAbility("reserve")) == expandedMaxValue,
                "the saved value was clamped on the first tick although the max was raised by then");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void corruptKeptEntryCostsOnlyTheKeptValues(GameTestHelper helper) {
        ServerPlayer player = playerHoldingSpoilsBountyAndTempo(helper);
        AbilityData loaded = AbilityData.CODEC
                .parse(NbtOps.INSTANCE, savedWithKeptEntry(player, "bounty", -1)).getOrThrow();
        helper.assertTrue(loaded.isGranted(devAbility("spoils")), "a corrupt kept entry lost the player's grants");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void resourceGainedAfterTheDeathClearDoesNotReachTheRespawnedPlayer(GameTestHelper helper) {
        ServerPlayer deadPlayer = playerHoldingSpoilsBountyAndTempo(helper);
        AbilityResources.clearAllLostOnDeath(deadPlayer);
        AbilityAPI.addResourceValue(deadPlayer, devAbility("bounty"), BOUNTY_VALUE);
        AbilityAPI.addResourceValue(deadPlayer, devAbility("tempo"), TEMPO_VALUE);
        ServerPlayer respawnedPlayer = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "kept_resource_test_respawned"));
        Tag copiedOnDeath = AbilityData.CODEC
                .encodeStart(NbtOps.INSTANCE, deadPlayer.getData(AbilityAttachments.ABILITY_DATA)).getOrThrow();
        respawnedPlayer.setData(AbilityAttachments.ABILITY_DATA,
                AbilityData.CODEC.parse(NbtOps.INSTANCE, copiedOnDeath).getOrThrow());
        AbilityResources.clearAllLostWhenPlayerIsReplaced(deadPlayer, respawnedPlayer, true);
        AbilityResources.restoreKeptAfterLoad(respawnedPlayer);
        assertValues(helper, respawnedPlayer, SPOILS_VALUE, 0, 0, "on the respawned player");
        assertValues(helper, deadPlayer, SPOILS_VALUE, 0, 0, "left on the dead player");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void persistenceConfigParsesItsNamesAndRejectsOthers(GameTestHelper helper) {
        Optional<AbilityResourcePersistence> parsed = AbilityConfig.ResourceConfig.CODEC
                .parse(JsonOps.INSTANCE, JsonParser.parseString("{\"persistence\": \"logout_and_death\"}"))
                .getOrThrow().persistence();
        helper.assertTrue(parsed.equals(Optional.of(AbilityResourcePersistence.LOGOUT_AND_DEATH)),
                "persistence name was not parsed");
        helper.assertTrue(AbilityConfig.ResourceConfig.CODEC
                .parse(JsonOps.INSTANCE, JsonParser.parseString("{\"persistence\": \"forever\"}")).isError(),
                "unknown persistence name was accepted");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void emptyKeptBarIsShownThenForgottenEvenWithIdleHidingOff(GameTestHelper helper) {
        ResourceLocation spoilsId = devAbility("spoils").getId();
        helper.assertTrue(!SyncResourcePayload.shownEmpty(spoilsId, AbilityAPI.MIN_LEVEL, 10).isCleared(),
                "an empty bar to show was read as a clear");
        helper.assertTrue(SyncResourcePayload.cleared(spoilsId).isCleared(), "a clear was not read as a clear");
        AbilityResourceState emptyBar = new AbilityResourceState();
        AbilityResourceState emptyBarWithIdleHidingOff = new AbilityResourceState();
        emptyBar.applySynced(ANY_COLORS, 0, 10, 0, 0, 0, true, List.of());
        emptyBarWithIdleHidingOff.applySynced(ANY_COLORS, 0, 10, 0, 0, 0, true, List.of());
        emptyBar.tickClientDisplay(IDLE_TICKS_BEFORE_HIDING);
        emptyBarWithIdleHidingOff.tickClientDisplay(0);
        helper.assertTrue(emptyBar.fadeAlpha() > 0 && !emptyBar.isFadedOut(), "empty kept bar was not shown");
        helper.assertTrue(emptyBarWithIdleHidingOff.fadeAlpha() > 0, "empty kept bar was not shown with hiding off");
        for (int tick = 0; tick < TICKS_LONG_ENOUGH_TO_FADE_EITHER_WAY; tick++) {
            emptyBar.tickClientDisplay(IDLE_TICKS_BEFORE_HIDING);
        }
        for (int tick = 0; tick < TICKS_LONG_ENOUGH_FOR_AN_EMPTY_BAR_TO_GO_WITH_HIDING_OFF; tick++) {
            emptyBarWithIdleHidingOff.tickClientDisplay(0);
        }
        helper.assertTrue(emptyBar.isFadedOut(), "idle empty bar was not forgotten");
        helper.assertTrue(emptyBarWithIdleHidingOff.isFadedOut(), "empty bar stayed forever with idle hiding off");
        AbilityResourceState spentToZero = new AbilityResourceState();
        spentToZero.applySynced(ANY_COLORS, 5, 10, 0, 0, 0, true, List.of());
        spentToZero.tickClientDisplay(IDLE_TICKS_BEFORE_HIDING);
        spentToZero.applySyncedClear();
        spentToZero.tickClientDisplay(IDLE_TICKS_BEFORE_HIDING);
        helper.assertTrue(spentToZero.isFadedOut(), "a cleared resource lingered as an empty bar");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void keptResourceHidesWhenIdleAndShowsAgainOnTheNextSync(GameTestHelper helper) {
        AbilityResourceState kept = new AbilityResourceState();
        AbilityResourceState notKept = new AbilityResourceState();
        AbilityResourceState keptWithHidingTurnedOff = new AbilityResourceState();
        kept.applySynced(ANY_COLORS, 5, 10, 0, 0, 0, true, List.of());
        notKept.applySynced(ANY_COLORS, 5, 10, 0, 0, 0, false, List.of());
        keptWithHidingTurnedOff.applySynced(ANY_COLORS, 5, 10, 0, 0, 0, true, List.of());
        kept.tickClientDisplay(IDLE_TICKS_BEFORE_HIDING);
        helper.assertTrue(kept.fadeAlpha() > 0, "kept resource was not shown after a sync");
        for (int tick = 0; tick < TICKS_LONG_ENOUGH_TO_FADE_EITHER_WAY; tick++) {
            kept.tickClientDisplay(IDLE_TICKS_BEFORE_HIDING);
            notKept.tickClientDisplay(IDLE_TICKS_BEFORE_HIDING);
            keptWithHidingTurnedOff.tickClientDisplay(0);
        }
        helper.assertTrue(kept.fadeAlpha() == 0, "idle kept resource did not hide");
        helper.assertTrue(!kept.isFadedOut(), "idle kept resource with a value was forgotten");
        helper.assertTrue(notKept.fadeAlpha() == 1, "resource that is not kept hid when idle");
        helper.assertTrue(keptWithHidingTurnedOff.fadeAlpha() == 1, "kept resource hid with hiding turned off");
        kept.applySynced(ANY_COLORS, 5, 10, 0, 0, 0, true, List.of());
        kept.tickClientDisplay(IDLE_TICKS_BEFORE_HIDING);
        helper.assertTrue(kept.fadeAlpha() > 0, "kept resource did not show again on the next sync");
        helper.succeed();
    }

    private static ServerPlayer playerHoldingAFullReserve(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "reserve_test_player"));
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, devAbility("reserve"));
        AbilityAPI.setResourceValue(player, devAbility("reserve"), ReserveAbility.MAX_VALUE);
        tick(player);
        return player;
    }

    private static void tick(ServerPlayer player) {
        player.tickCount++;
        AbilityAPI.serverTick(player);
    }

    private static boolean sentOneBarOf(List<SyncResourcePayload> sentPayloads, int value, int maxValue) {
        return sentPayloads.size() == 1 && sentPayloads.getFirst().value() == value
                && sentPayloads.getFirst().maxValue() == maxValue;
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void grantingAnAbilityTheMaxValueHookReadsGrowsTheBarOnTheNextTick(GameTestHelper helper) {
        ServerPlayer player = playerHoldingAFullReserve(helper);
        int expandedMaxValue = ReserveAbility.MAX_VALUE + ReserveAbility.MAX_VALUE_GAINED_FROM_EXPANSION;
        helper.assertTrue(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == ReserveAbility.ARMOR_TOUGHNESS_WHILE_FULL,
                "the full reserve did not grant its armor toughness");
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, devAbility("reserve_expansion"));
        List<SyncResourcePayload> sentOnTheNextTick = resourcePayloadsSentBy(player, () -> tick(player));
        helper.assertTrue(sentOneBarOf(sentOnTheNextTick, ReserveAbility.MAX_VALUE, expandedMaxValue),
                "the grown bar was not sent once on the next tick: " + sentOnTheNextTick);
        helper.assertTrue(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 0,
                "the reserve kept its full bar armor toughness after the bar grew past its value");
        List<SyncResourcePayload> sentWhileUnchanged = resourcePayloadsSentBy(player, () -> tick(player));
        helper.assertTrue(sentWhileUnchanged.isEmpty(), "an unchanged bar was sent again: " + sentWhileUnchanged);
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void revokingAnAbilityTheMaxValueHookReadsShrinksTheBarAndClampsItsValueOnTheNextTick(GameTestHelper helper) {
        ServerPlayer player = playerHoldingAFullReserve(helper);
        int expandedMaxValue = ReserveAbility.MAX_VALUE + ReserveAbility.MAX_VALUE_GAINED_FROM_EXPANSION;
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, devAbility("reserve_expansion"));
        helper.assertTrue(AbilityAPI.setResourceValue(player, devAbility("reserve"), expandedMaxValue) == expandedMaxValue,
                "the expanded reserve could not be filled");
        tick(player);
        AbilityAPI.revoke(player, TEST_GRANT_SOURCE, devAbility("reserve_expansion"));
        List<SyncResourcePayload> sentOnTheNextTick = resourcePayloadsSentBy(player, () -> tick(player));
        helper.assertTrue(sentOneBarOf(sentOnTheNextTick, ReserveAbility.MAX_VALUE, ReserveAbility.MAX_VALUE),
                "the shrunk bar was not sent once on the next tick: " + sentOnTheNextTick);
        helper.assertTrue(AbilityAPI.getResourceValue(player, devAbility("reserve")) == ReserveAbility.MAX_VALUE,
                "the value was not clamped to the shrunk bar");
        helper.assertTrue(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == ReserveAbility.ARMOR_TOUGHNESS_WHILE_FULL,
                "the clamped reserve is full but did not grant its armor toughness");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void switchingOffAPassiveTheMaxValueHookReadsShrinksTheBarOnTheNextTick(GameTestHelper helper) {
        ServerPlayer player = playerHoldingAFullReserve(helper);
        PassiveAbility expansion = (PassiveAbility) devAbility("reserve_expansion");
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, expansion);
        tick(player);
        AbilityAPI.setPassiveEnabled(player, expansion, false);
        List<SyncResourcePayload> sentOnTheNextTick = resourcePayloadsSentBy(player, () -> tick(player));
        helper.assertTrue(sentOneBarOf(sentOnTheNextTick, ReserveAbility.MAX_VALUE, ReserveAbility.MAX_VALUE),
                "the shrunk bar was not sent once on the next tick: " + sentOnTheNextTick);
        helper.succeed();
    }
}

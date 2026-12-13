package net.silvertide.player_abilities.dev;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.AbilityResourceColors;
import net.silvertide.player_abilities.api.AbilityResourcePersistence;
import net.silvertide.player_abilities.config.AbilityConfig;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.AbilityData;
import net.silvertide.player_abilities.data.AbilityResourceState;
import net.silvertide.player_abilities.resource.AbilityResources;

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
    private static final int IDLE_TICKS_BEFORE_HIDING = 5;
    private static final int TICKS_LONG_ENOUGH_TO_FADE_EITHER_WAY = 20;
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
        assertValues(helper, player, SPOILS_VALUE + 1, 10, 0, "after gaining on loaded resources");
        Tag savedAgain = AbilityData.CODEC.encodeStart(NbtOps.INSTANCE, player.getData(AbilityAttachments.ABILITY_DATA))
                .getOrThrow();
        player.setData(AbilityAttachments.ABILITY_DATA,
                AbilityData.CODEC.parse(NbtOps.INSTANCE, savedAgain).getOrThrow());
        AbilityResources.restoreKeptAfterLoad(player);
        assertValues(helper, player, SPOILS_VALUE + 1, 10, 0, "after a second save and load");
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
    public static void resourceNoLongerKeptByConfigIsDroppedOnLoad(GameTestHelper helper) {
        ServerPlayer player = playerHoldingSpoilsBountyAndTempo(helper);
        Tag saved = AbilityData.CODEC.encodeStart(NbtOps.INSTANCE, player.getData(AbilityAttachments.ABILITY_DATA))
                .getOrThrow();
        AbilityData loaded = AbilityData.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        loaded.getOrCreateResourceAsNewestGain(devAbility("tempo"));
        player.setData(AbilityAttachments.ABILITY_DATA, loaded);
        AbilityResources.restoreKeptAfterLoad(player);
        helper.assertTrue(loaded.getResourceState(devAbility("tempo")) == null,
                "a loaded resource that is not kept was not dropped");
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
    public static void keptResourceHidesWhenIdleAndShowsAgainOnTheNextSync(GameTestHelper helper) {
        AbilityResourceState kept = new AbilityResourceState();
        AbilityResourceState notKept = new AbilityResourceState();
        AbilityResourceState keptWithHidingTurnedOff = new AbilityResourceState();
        kept.applySynced(ANY_COLORS, 5, 10, 0, 0, 0, true);
        notKept.applySynced(ANY_COLORS, 5, 10, 0, 0, 0, false);
        keptWithHidingTurnedOff.applySynced(ANY_COLORS, 5, 10, 0, 0, 0, true);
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
        kept.applySynced(ANY_COLORS, 5, 10, 0, 0, 0, true);
        kept.tickClientDisplay(IDLE_TICKS_BEFORE_HIDING);
        helper.assertTrue(kept.fadeAlpha() > 0, "kept resource did not show again on the next sync");
        helper.succeed();
    }
}

package net.silvertide.player_abilities.dev;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.redspace.ironsspellbooks.data.MagicData;
import io.redspace.ironsspellbooks.events.ChangeManaEvent;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.config.AbilityConfig;
import net.silvertide.player_abilities.data.AbilityAttachments;

import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder(PlayerAbilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DevManaCostGameTests {
    private static final String EMPTY_TEMPLATE = "empty";
    private static final ResourceLocation TEST_GRANT_SOURCE =
            ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "mana_cost_test");
    private static final float FULL_MANA = 100.0f;
    private static final float WOUNDED_HEALTH = 4.0f;
    private static final int SOUL_ECHO_MANA_COST_IN_DATAPACK = 15;

    private DevManaCostGameTests() {
    }

    private static Ability devAbility(String path) {
        return AbilityRegistry.ABILITIES.get(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, path));
    }

    private static ActiveAbility soulMend() {
        return (ActiveAbility) devAbility("soul_mend");
    }

    private static ActiveAbility soulBurst() {
        return (ActiveAbility) devAbility("soul_burst");
    }

    private static ServerPlayer soulCaster(GameTestHelper helper, float mana, int soulShards) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "mana_cost_test_player"));
        player.setGameMode(GameType.SURVIVAL);
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, devAbility("soul_shards"));
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, soulMend());
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, soulBurst());
        AbilityAPI.setResourceValue(player, devAbility("soul_shards"), soulShards);
        MagicData.get(player).setMana(mana);
        return player;
    }

    private static float mana(ServerPlayer player) {
        return MagicData.get(player).getMana();
    }

    private static int soulShards(ServerPlayer player) {
        return AbilityAPI.getResourceValue(player, devAbility("soul_shards"));
    }

    private static boolean hasStoppedUsing(ServerPlayer player) {
        return player.getData(AbilityAttachments.ABILITY_DATA).getActiveUse().isEmpty();
    }

    private static void tickThroughSoulBurstCharge(ServerPlayer player) {
        for (int tick = 0; tick < SoulBurstAbility.CHARGE_TICKS; tick++) {
            player.tickCount++;
            AbilityAPI.serverTick(player);
        }
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void castIsRefusedWithoutEnoughManaAndSpendsNothing(GameTestHelper helper) {
        float tooLittleMana = SoulMendAbility.MANA_COST - 1;
        ServerPlayer player = soulCaster(helper, tooLittleMana, 0);
        helper.assertTrue(!AbilityAPI.use(player, soulMend()), "cast went through without enough mana");
        helper.assertTrue(mana(player) == tooLittleMana, "a refused cast changed mana to " + mana(player));
        helper.assertTrue(AbilityAPI.getCooldown(player, soulMend()).isEmpty(), "a refused cast started the cooldown");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void castSpendsItsManaCost(GameTestHelper helper) {
        ServerPlayer player = soulCaster(helper, FULL_MANA, 0);
        helper.assertTrue(AbilityAPI.use(player, soulMend()), "cast was refused with enough mana");
        helper.assertTrue(mana(player) == FULL_MANA - SoulMendAbility.MANA_COST, "mana after the cast was " + mana(player));
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void manaStopsAtZeroWhenAnotherModRaisesTheAmountSpent(GameTestHelper helper) {
        ServerPlayer player = soulCaster(helper, FULL_MANA, 0);
        Consumer<ChangeManaEvent> spendMoreThanThePlayerHas = event -> {
            if (event.getEntity() == player) {
                event.setAmount(-FULL_MANA - 1);
            }
        };
        NeoForge.EVENT_BUS.addListener(ChangeManaEvent.class, spendMoreThanThePlayerHas);
        try {
            helper.assertTrue(AbilityAPI.use(player, soulMend()), "cast was refused with enough mana");
        } finally {
            NeoForge.EVENT_BUS.unregister(spendMoreThanThePlayerHas);
        }
        helper.assertTrue(mana(player) == 0, "mana after overspending was " + mana(player));
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void castWorksWithoutTheOptionalSoulShards(GameTestHelper helper) {
        ServerPlayer player = soulCaster(helper, FULL_MANA, SoulMendAbility.SOUL_SHARDS_TO_EMPOWER - 1);
        player.setHealth(WOUNDED_HEALTH);
        helper.assertTrue(AbilityAPI.use(player, soulMend()), "cast was refused for lacking optional soul shards");
        helper.assertTrue(player.getHealth() == WOUNDED_HEALTH + SoulMendAbility.HEALTH_MENDED,
                "health after a plain cast was " + player.getHealth());
        helper.assertTrue(soulShards(player) == SoulMendAbility.SOUL_SHARDS_TO_EMPOWER - 1,
                "a plain cast spent soul shards, leaving " + soulShards(player));
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void heldSoulShardsAreSpentToEmpowerTheCast(GameTestHelper helper) {
        ServerPlayer player = soulCaster(helper, FULL_MANA, SoulMendAbility.SOUL_SHARDS_TO_EMPOWER);
        player.setHealth(WOUNDED_HEALTH);
        helper.assertTrue(AbilityAPI.use(player, soulMend()), "empowered cast was refused");
        helper.assertTrue(player.getHealth() == WOUNDED_HEALTH + SoulMendAbility.HEALTH_MENDED_WHEN_EMPOWERED,
                "health after an empowered cast was " + player.getHealth());
        helper.assertTrue(soulShards(player) == 0, "an empowered cast left " + soulShards(player) + " soul shards");
        helper.assertTrue(mana(player) == FULL_MANA - SoulMendAbility.MANA_COST, "mana after the cast was " + mana(player));
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void castNeedingSoulShardsAndManaIsRefusedWhenEitherIsShort(GameTestHelper helper) {
        ServerPlayer shortOnMana = soulCaster(helper, SoulBurstAbility.MANA_COST - 1, SoulBurstAbility.SOUL_SHARDS_COST);
        helper.assertTrue(!AbilityAPI.use(shortOnMana, soulBurst()), "cast began without enough mana");
        helper.assertTrue(soulShards(shortOnMana) == SoulBurstAbility.SOUL_SHARDS_COST, "a refused cast spent soul shards");

        ServerPlayer shortOnShards = soulCaster(helper, FULL_MANA, SoulBurstAbility.SOUL_SHARDS_COST - 1);
        helper.assertTrue(!AbilityAPI.use(shortOnShards, soulBurst()), "cast began without enough soul shards");
        helper.assertTrue(mana(shortOnShards) == FULL_MANA, "a refused cast spent mana");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void chargedCastPaysSoulShardsAndManaWhenItCompletes(GameTestHelper helper) {
        ServerPlayer player = soulCaster(helper, FULL_MANA, SoulBurstAbility.SOUL_SHARDS_COST);
        helper.assertTrue(AbilityAPI.use(player, soulBurst()), "cast was refused with both costs met");
        helper.assertTrue(mana(player) == FULL_MANA, "mana was spent before the charge completed");
        tickThroughSoulBurstCharge(player);
        helper.assertTrue(hasStoppedUsing(player), "charge did not end");
        helper.assertTrue(mana(player) == FULL_MANA - SoulBurstAbility.MANA_COST, "mana after the charge was " + mana(player));
        helper.assertTrue(soulShards(player) == 0, "charge left " + soulShards(player) + " soul shards");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void chargedCastIsCancelledWhenManaRunsOutBeforeItCompletes(GameTestHelper helper) {
        float manaLeftAfterOtherSpending = SoulBurstAbility.MANA_COST - 1;
        ServerPlayer player = soulCaster(helper, FULL_MANA, SoulBurstAbility.SOUL_SHARDS_COST);
        helper.assertTrue(AbilityAPI.use(player, soulBurst()), "cast was refused with both costs met");
        MagicData.get(player).setMana(manaLeftAfterOtherSpending);
        tickThroughSoulBurstCharge(player);
        helper.assertTrue(hasStoppedUsing(player), "charge did not end");
        helper.assertTrue(AbilityAPI.getCooldown(player, soulBurst()).isEmpty(), "charge completed without enough mana");
        helper.assertTrue(mana(player) == manaLeftAfterOtherSpending, "a cancelled charge spent mana");
        helper.assertTrue(soulShards(player) == SoulBurstAbility.SOUL_SHARDS_COST, "a cancelled charge spent soul shards");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void triggeredAbilityNeedsAndSpendsTheManaCostFromItsDatapackConfig(GameTestHelper helper) {
        RecordingTriggerAbility soulEcho = (RecordingTriggerAbility) devAbility("soul_echo");
        float tooLittleMana = SOUL_ECHO_MANA_COST_IN_DATAPACK - 1;
        ServerPlayer player = soulCaster(helper, tooLittleMana, 0);
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, soulEcho);
        helper.assertTrue(!AbilityAPI.trigger(player, soulEcho), "trigger fired without enough mana");
        helper.assertTrue(mana(player) == tooLittleMana, "a trigger that did not fire changed mana to " + mana(player));
        MagicData.get(player).setMana(FULL_MANA);
        helper.assertTrue(AbilityAPI.trigger(player, soulEcho), "trigger did not fire with enough mana");
        helper.assertTrue(mana(player) == FULL_MANA - SOUL_ECHO_MANA_COST_IN_DATAPACK, "mana after the trigger was " + mana(player));
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void creativePlayerCastsWithoutMana(GameTestHelper helper) {
        ServerPlayer player = soulCaster(helper, 0, 0);
        player.setGameMode(GameType.CREATIVE);
        helper.assertTrue(AbilityAPI.use(player, soulMend()), "creative cast was refused for lacking mana");
        helper.assertTrue(mana(player) == 0, "creative cast changed mana to " + mana(player));
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void manaCostConfigParsesPerLevelListsAndRejectsNegatives(GameTestHelper helper) {
        AbilityConfig config = AbilityConfig.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"mana_cost\": [10, 25]}")).getOrThrow();
        helper.assertTrue(config.costs().manaCost().orElseThrow().resolve(2) == 25, "level 2 mana cost was not read");
        helper.assertTrue(AbilityConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"mana_cost\": -5}"))
                .result().isEmpty(), "a negative mana cost was accepted");
        helper.succeed();
    }
}

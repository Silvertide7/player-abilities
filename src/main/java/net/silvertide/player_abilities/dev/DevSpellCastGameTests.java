package net.silvertide.player_abilities.dev;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.redspace.ironsspellbooks.api.events.CounterSpellEvent;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.config.AbilityConfig;
import net.silvertide.player_abilities.config.AbilityConfigs;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.ActiveUse;

import java.util.Optional;
import java.util.UUID;

@GameTestHolder(PlayerAbilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DevSpellCastGameTests {
    private static final String EMPTY_TEMPLATE = "empty";
    private static final ResourceLocation TEST_GRANT_SOURCE =
            ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "spell_cast_test");
    private static final String FIREBALL_SPELL_ID = "irons_spellbooks:fireball";
    private static final float FULL_MANA = 100.0f;
    private static final float DAMAGE_AMOUNT = 2.0f;

    private DevSpellCastGameTests() {
    }

    private static Ability devAbility(String path) {
        return AbilityRegistry.ABILITIES.get(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, path));
    }

    private static ActiveAbility activeDevAbility(String path) {
        return (ActiveAbility) devAbility(path);
    }

    private static ServerPlayer playerChannelling(GameTestHelper helper, ActiveAbility ability) {
        ServerPlayer player = playerAbleToSoulBurst(helper);
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, ability);
        helper.assertTrue(AbilityAPI.use(player, ability), ability.getId() + " was refused");
        return player;
    }

    private static ActiveAbility soulBurst() {
        return (ActiveAbility) devAbility("soul_burst");
    }

    private static ServerPlayer playerAbleToSoulBurst(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "spell_cast_test_player"));
        player.setGameMode(GameType.SURVIVAL);
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, devAbility("soul_shards"));
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, soulBurst());
        AbilityAPI.setResourceValue(player, devAbility("soul_shards"), SoulBurstAbility.SOUL_SHARDS_COST);
        MagicData.getPlayerMagicData(player).setMana(FULL_MANA);
        return player;
    }

    private static ServerPlayer playerChargingSoulBurst(GameTestHelper helper) {
        ServerPlayer player = playerAbleToSoulBurst(helper);
        helper.assertTrue(AbilityAPI.use(player, soulBurst()), "soul burst was refused");
        return player;
    }

    private static boolean isUsing(ServerPlayer player) {
        return AbilityAPI.getActiveUse(player).isPresent();
    }

    private static Optional<ResourceLocation> animationOfUse(ServerPlayer player) {
        return player.getData(AbilityAttachments.ABILITY_DATA).getActiveUse().flatMap(ActiveUse::getAnimationId);
    }

    private static boolean isFireballRefusedFor(ServerPlayer player) {
        return NeoForge.EVENT_BUS.post(new SpellPreCastEvent(player, FIREBALL_SPELL_ID, 1,
                SchoolRegistry.FIRE.get(), CastSource.SPELLBOOK)).isCanceled();
    }

    private static void damageAndTick(ServerPlayer player, DamageSource damage) {
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(player, new DamageContainer(damage, DAMAGE_AMOUNT)));
        player.tickCount++;
        AbilityAPI.serverTick(player);
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void abilityIsRefusedWhileCastingASpell(GameTestHelper helper) {
        ServerPlayer player = playerAbleToSoulBurst(helper);
        MagicData.getPlayerMagicData(player).getSyncedData().setIsCasting(true, FIREBALL_SPELL_ID, 1, "");
        helper.assertTrue(!AbilityAPI.use(player, soulBurst()), "ability began during a spell cast");
        MagicData.getPlayerMagicData(player).getSyncedData().setIsCasting(false, "", 0, "");
        helper.assertTrue(AbilityAPI.use(player, soulBurst()), "ability was refused after the spell cast ended");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void instantAbilityIsRefusedWhileCastingASpell(GameTestHelper helper) {
        ActiveAbility soulMend = activeDevAbility("soul_mend");
        ServerPlayer player = playerAbleToSoulBurst(helper);
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, soulMend);
        MagicData.getPlayerMagicData(player).getSyncedData().setIsCasting(true, FIREBALL_SPELL_ID, 1, "");
        helper.assertTrue(!AbilityAPI.use(player, soulMend), "instant ability was used during a spell cast");
        helper.assertTrue(MagicData.getPlayerMagicData(player).getMana() == FULL_MANA, "a refused ability spent mana");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void spellIsRefusedOnlyWhileAnAbilityIsBeingUsed(GameTestHelper helper) {
        ServerPlayer player = playerAbleToSoulBurst(helper);
        helper.assertTrue(!isFireballRefusedFor(player), "spell was refused with no ability in use");
        helper.assertTrue(AbilityAPI.use(player, soulBurst()), "soul burst was refused");
        helper.assertTrue(isFireballRefusedFor(player), "spell was allowed during an ability use");
        AbilityAPI.cancelUse(player);
        helper.assertTrue(!isFireballRefusedFor(player), "spell was refused after the ability use ended");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void counterspellCancelsTheUseAndCostsOnlyTheCooldown(GameTestHelper helper) {
        ServerPlayer player = playerChargingSoulBurst(helper);
        NeoForge.EVENT_BUS.post(new CounterSpellEvent(player, player));
        helper.assertTrue(!isUsing(player), "counterspell left the use running");
        helper.assertTrue(AbilityAPI.getCooldown(player, soulBurst()).isPresent(), "counterspell did not start the cooldown");
        helper.assertTrue(MagicData.getPlayerMagicData(player).getMana() == FULL_MANA, "a countered use spent mana");
        helper.assertTrue(AbilityAPI.getResourceValue(player, devAbility("soul_shards")) == SoulBurstAbility.SOUL_SHARDS_COST,
                "a countered use spent soul shards");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void damageTaggedAsNeverInterruptingKeepsTheUse(GameTestHelper helper) {
        ServerPlayer player = playerChargingSoulBurst(helper);
        damageAndTick(player, player.damageSources().fall());
        helper.assertTrue(isUsing(player), "fall damage interrupted the use");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void otherDamageStillInterruptsTheUse(GameTestHelper helper) {
        ServerPlayer player = playerChargingSoulBurst(helper);
        damageAndTick(player, player.damageSources().generic());
        helper.assertTrue(!isUsing(player), "untagged damage did not interrupt the use");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void hitRightAfterTaggedDamageStillInterruptsTheUse(GameTestHelper helper) {
        ServerPlayer player = playerChargingSoulBurst(helper);
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(player, new DamageContainer(player.damageSources().onFire(), DAMAGE_AMOUNT)));
        damageAndTick(player, player.damageSources().generic());
        helper.assertTrue(!isUsing(player), "a hit in the same tick as fire damage did not interrupt the use");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void counterspellLeavesAnAbilityThatCannotBeCounteredRunning(GameTestHelper helper) {
        ActiveAbility meditation = (ActiveAbility) devAbility("restful_meditation");
        ServerPlayer player = playerAbleToSoulBurst(helper);
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, meditation);
        helper.assertTrue(AbilityAPI.use(player, meditation), "meditation was refused");
        NeoForge.EVENT_BUS.post(new CounterSpellEvent(player, player));
        helper.assertTrue(isUsing(player), "counterspell cancelled an ability that cannot be countered");
        helper.assertTrue(AbilityAPI.getCooldown(player, meditation).isEmpty(), "counterspell put it on cooldown");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void datapackConfigOverridesTheAnimationAndWhetherTheAbilityCanBeCountered(GameTestHelper helper) {
        ActiveAbility wardedFocus = activeDevAbility("warded_focus");
        helper.assertTrue(wardedFocus.getUseAnimation(AbilityAPI.MIN_LEVEL).isEmpty() && wardedFocus.canBeCountered(),
                "warded focus no longer relies on its datapack config");
        helper.assertTrue(AbilityConfigs.useAnimation(wardedFocus, AbilityAPI.MIN_LEVEL)
                        .equals(Optional.of(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "kneeling_prayer"))),
                "use_animation from the datapack was not used");
        ServerPlayer player = playerChannelling(helper, wardedFocus);
        NeoForge.EVENT_BUS.post(new CounterSpellEvent(player, player));
        helper.assertTrue(isUsing(player), "can_be_countered from the datapack was not used");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void counterspellTakesOneChargeFromAnAbilityWithSeveral(GameTestHelper helper) {
        ActiveAbility twinFocus = activeDevAbility("twin_focus");
        ServerPlayer player = playerChannelling(helper, twinFocus);
        NeoForge.EVENT_BUS.post(new CounterSpellEvent(player, player));
        helper.assertTrue(!isUsing(player), "counterspell left the use running");
        helper.assertTrue(AbilityAPI.getCharges(player, twinFocus) == 1,
                "charges after one counterspell were " + AbilityAPI.getCharges(player, twinFocus));
        helper.assertTrue(AbilityAPI.use(player, twinFocus), "the remaining charge could not be used");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void animationPlayedAsAUseCompletesIsLeftForItsCallerToStop(GameTestHelper helper) {
        ServerPlayer player = playerChargingSoulBurst(helper);
        player.getData(AbilityAttachments.ABILITY_DATA).markUseCompleting();
        AbilityAPI.playAnimation(player, ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "long_cast_finish"));
        helper.assertTrue(animationOfUse(player).isEmpty(), "the ending use would stop the finish animation");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void canBeCounteredParsesFromConfig(GameTestHelper helper) {
        AbilityConfig config = AbilityConfig.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"can_be_countered\": false}")).getOrThrow();
        helper.assertTrue(config.use().canBeCountered().equals(Optional.of(false)), "can_be_countered did not parse");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void counterspellDoesNothingToAPlayerNotUsingAnAbility(GameTestHelper helper) {
        ServerPlayer player = playerAbleToSoulBurst(helper);
        NeoForge.EVENT_BUS.post(new CounterSpellEvent(player, player));
        helper.assertTrue(AbilityAPI.getCooldown(player, soulBurst()).isEmpty(), "counterspell started a cooldown with nothing in use");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void useRemembersTheAnimationItHasToStop(GameTestHelper helper) {
        ResourceLocation animationPlayedMidUse = ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "long_cast");
        ServerPlayer player = playerChargingSoulBurst(helper);
        helper.assertTrue(animationOfUse(player).equals(Optional.of(SoulBurstAbility.CHARGE_ANIMATION)),
                "the use did not start with its declared animation");
        AbilityAPI.playAnimation(player, animationPlayedMidUse);
        helper.assertTrue(animationOfUse(player).equals(Optional.of(animationPlayedMidUse)),
                "an animation played during the use would not be stopped when it ends");
        AbilityAPI.stopAnimation(player);
        helper.assertTrue(animationOfUse(player).isEmpty(), "a stopped animation would be stopped again when the use ends");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void useAnimationIsDeclaredByTheAbilityAndParsesFromConfig(GameTestHelper helper) {
        helper.assertTrue(AbilityConfigs.useAnimation(soulBurst(), AbilityAPI.MIN_LEVEL)
                .equals(Optional.of(SoulBurstAbility.CHARGE_ANIMATION)), "declared use animation was not read");
        AbilityConfig config = AbilityConfig.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"use_animation\": \"irons_spellbooks:long_cast\"}")).getOrThrow();
        helper.assertTrue(config.use().useAnimation().orElseThrow().resolve(AbilityAPI.MIN_LEVEL)
                        .equals(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "long_cast")),
                "use_animation was not read from config");
        helper.succeed();
    }
}

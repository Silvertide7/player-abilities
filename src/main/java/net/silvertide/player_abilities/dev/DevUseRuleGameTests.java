package net.silvertide.player_abilities.dev;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.silvertide.player_abilities.api.UseMovement;
import net.silvertide.player_abilities.config.AbilityConfig;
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
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.attribute.UseMovementModifiers;
import net.silvertide.player_abilities.data.AbilityAttachments;

import java.util.UUID;

@GameTestHolder(PlayerAbilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DevUseRuleGameTests {
    private static final String EMPTY_TEMPLATE = "empty";
    private static final ResourceLocation TEST_GRANT_SOURCE =
            ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "use_rule_test");
    private static final int DAMAGE_HURT_TIME = 10;
    private static final double SPEED_TOLERANCE = 1.0E-6;
    private static final Vec3 JUMP_BOOSTED_MOTION = new Vec3(0.2, 0.62, 0.0);

    private DevUseRuleGameTests() {
    }

    private static ActiveAbility devAbility(String path) {
        return (ActiveAbility) AbilityRegistry.ABILITIES.get(
                ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, path));
    }

    private static ServerPlayer playerWith(GameTestHelper helper, ActiveAbility ability) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "use_rule_test_player"));
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, ability);
        return player;
    }

    private static ServerPlayer playerUsing(GameTestHelper helper, ActiveAbility ability) {
        ServerPlayer player = playerWith(helper, ability);
        helper.assertTrue(AbilityAPI.use(player, ability), "use of " + ability.getId() + " was refused");
        return player;
    }

    private static void tick(ServerPlayer player, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            player.tickCount++;
            AbilityAPI.serverTick(player);
        }
    }

    private static boolean hasSpeedModifier(ServerPlayer player) {
        return player.getAttributes().hasModifier(Attributes.MOVEMENT_SPEED, UseMovementModifiers.MODIFIER_ID);
    }

    private static boolean isUsing(ServerPlayer player) {
        return player.getData(AbilityAttachments.ABILITY_DATA).getActiveUse().isPresent();
    }

    private static void assertSlowedDuringUse(GameTestHelper helper, ServerPlayer player) {
        double baseSpeed = player.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        double expectedSpeed = baseSpeed * RestfulMeditationAbility.MEDITATION_SPEED_MULTIPLIER;
        helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - expectedSpeed) < SPEED_TOLERANCE,
                "meditating speed was " + player.getAttributeValue(Attributes.MOVEMENT_SPEED) + ", expected " + expectedSpeed);
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void slowIsRemovedWhenTheUseFinishes(GameTestHelper helper) {
        ActiveAbility meditation = devAbility("restful_meditation");
        ServerPlayer player = playerUsing(helper, meditation);
        assertSlowedDuringUse(helper, player);
        tick(player, meditation.getUseTicks(AbilityAPI.MIN_LEVEL));
        helper.assertTrue(!isUsing(player), "use did not end");
        helper.assertTrue(AbilityAPI.getCooldown(player, meditation).isPresent(), "use was cancelled instead of finishing");
        helper.assertTrue(!hasSpeedModifier(player), "slow outlived a finished use");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void slowIsRemovedWhenTheUseIsCancelled(GameTestHelper helper) {
        ServerPlayer player = playerUsing(helper, devAbility("restful_meditation"));
        assertSlowedDuringUse(helper, player);
        AbilityAPI.cancelUse(player);
        helper.assertTrue(!hasSpeedModifier(player), "slow outlived a cancelled use");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void slowIsRemovedWhenDamageInterruptsTheUse(GameTestHelper helper) {
        ServerPlayer player = playerUsing(helper, devAbility("restful_meditation"));
        assertSlowedDuringUse(helper, player);
        player.hurtTime = DAMAGE_HURT_TIME;
        tick(player, 1);
        helper.assertTrue(!isUsing(player), "damage did not interrupt the use");
        helper.assertTrue(!hasSpeedModifier(player), "slow outlived a damage interrupt");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void frozenUseZeroesSpeedAndJumpUntilItEnds(GameTestHelper helper) {
        ServerPlayer player = playerUsing(helper, devAbility("frozen_focus"));
        helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.0, "frozen speed was not 0");
        helper.assertTrue(player.getAttributeValue(Attributes.JUMP_STRENGTH) == 0.0, "frozen jump was not 0");
        AbilityAPI.cancelUse(player);
        helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED)
                == player.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), "speed did not return after the freeze");
        helper.assertTrue(player.getAttributeValue(Attributes.JUMP_STRENGTH)
                == player.getAttributeBaseValue(Attributes.JUMP_STRENGTH), "jump did not return after the freeze");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void driftAllowanceIsHorizontalAndUsesTheAbilityValue(GameTestHelper helper) {
        ServerPlayer player = playerUsing(helper, devAbility("wide_focus"));
        double startX = player.getX();
        double startY = player.getY();
        double startZ = player.getZ();
        player.setPos(startX + 2.0, startY + 5.0, startZ);
        tick(player, 1);
        helper.assertTrue(isUsing(player), "a 2-block move or a vertical move cancelled a 3-block allowance");
        player.setPos(startX + 4.0, startY, startZ);
        tick(player, 1);
        helper.assertTrue(!isUsing(player), "a 4-block move did not cancel a 3-block allowance");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void groundedAbilityIsRefusedInTheAir(GameTestHelper helper) {
        ActiveAbility groundedFocus = devAbility("grounded_focus");
        ServerPlayer player = playerWith(helper, groundedFocus);
        player.setOnGround(false);
        helper.assertTrue(!AbilityAPI.use(player, groundedFocus), "grounded ability was cast in the air");
        player.setOnGround(true);
        helper.assertTrue(AbilityAPI.use(player, groundedFocus), "grounded ability was refused on the ground");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void groundedUseIsCancelledWhenThePlayerLeavesTheGround(GameTestHelper helper) {
        ActiveAbility groundedFocus = devAbility("grounded_focus");
        ServerPlayer player = playerWith(helper, groundedFocus);
        player.setOnGround(true);
        AbilityAPI.use(player, groundedFocus);
        tick(player, 1);
        helper.assertTrue(isUsing(player), "grounded use ended while the player stood still");
        player.setOnGround(false);
        tick(player, 1);
        helper.assertTrue(!isUsing(player), "grounded use survived the player leaving the ground");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void slowIsRemovedWhenTheAbilityIsRevokedMidUse(GameTestHelper helper) {
        ActiveAbility meditation = devAbility("restful_meditation");
        ServerPlayer player = playerUsing(helper, meditation);
        AbilityAPI.revoke(player, TEST_GRANT_SOURCE, meditation);
        helper.assertTrue(!isUsing(player), "revoking did not end the use");
        helper.assertTrue(!hasSpeedModifier(player), "slow outlived the ability being revoked");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void frozenPlayerCannotJumpEvenWithJumpBoost(GameTestHelper helper) {
        ServerPlayer player = playerUsing(helper, devAbility("frozen_focus"));
        player.setDeltaMovement(JUMP_BOOSTED_MOTION);
        NeoForge.EVENT_BUS.post(new LivingEvent.LivingJumpEvent(player));
        helper.assertTrue(player.getDeltaMovement().equals(Vec3.ZERO), "frozen player kept jump motion " + player.getDeltaMovement());
        AbilityAPI.cancelUse(player);
        player.setDeltaMovement(JUMP_BOOSTED_MOTION);
        NeoForge.EVENT_BUS.post(new LivingEvent.LivingJumpEvent(player));
        helper.assertTrue(player.getDeltaMovement().equals(JUMP_BOOSTED_MOTION), "jump was still blocked after the freeze ended");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void useConfigParsesNamesNumbersAndPerLevelListsAndRoundTrips(GameTestHelper helper) {
        AbilityConfig config = AbilityConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"use_movement\": [0.3, \"frozen\", \"normal\"], \"use_drift_blocks\": 2.5}")).getOrThrow();
        helper.assertTrue(config.use().useMovement().orElseThrow().resolve(1).equals(UseMovement.slowed(0.3)), "level 1 was not slowed 0.3");
        helper.assertTrue(config.use().useMovement().orElseThrow().resolve(2).equals(UseMovement.FROZEN), "level 2 was not frozen");
        helper.assertTrue(config.use().useMovement().orElseThrow().resolve(3).equals(UseMovement.NORMAL), "level 3 was not normal");
        helper.assertTrue(config.use().useDriftBlocks().orElseThrow().resolve(1) == 2.5, "drift blocks did not parse");
        Tag encoded = AbilityConfig.CODEC.encodeStart(NbtOps.INSTANCE, config).getOrThrow();
        helper.assertTrue(AbilityConfig.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow().equals(config), "NBT round trip changed the config");
        for (String rejected : new String[]{"{\"use_movement\": 1.5}", "{\"use_movement\": \"Frozen\"}", "{\"use_drift_blocks\": -1}"}) {
            helper.assertTrue(AbilityConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(rejected)).result().isEmpty(),
                    "accepted " + rejected);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void throwingUseHooksAreSkippedAndTheUseStillEnds(GameTestHelper helper) {
        ActiveAbility throwingHooks = devAbility("throwing_hooks");
        ServerPlayer player = playerUsing(helper, throwingHooks);
        tick(player, ThrowingHooksAbility.USE_TICKS + 1);
        helper.assertTrue(!isUsing(player), "a throwing onUseComplete left the use in progress");
        helper.assertTrue(AbilityAPI.use(player, throwingHooks), "the ability could not be used again after hooks threw");
        AbilityAPI.cancelUse(player);
        helper.assertTrue(!isUsing(player), "a throwing onUseComplete stopped the use being cancelled");
        helper.succeed();
    }
}

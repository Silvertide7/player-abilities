package net.silvertide.player_abilities.dev;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.PassiveAbility;
import net.silvertide.player_abilities.config.AbilityConfig;

import java.util.OptionalDouble;
import java.util.UUID;

@GameTestHolder(PlayerAbilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DevResourceGrantGameTests {
    private static final String EMPTY_TEMPLATE = "empty";
    private static final ResourceLocation TEST_GRANT_SOURCE =
            ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "resource_grant_test");
    private static final int MOMENTUM_MAX = 10;
    private static final int MOMENTUM_HOLD_TICKS = 60;
    private static final int MOMENTUM_DECAY_INTERVAL_TICKS = 10;
    private static final double AMOUNT_TOLERANCE = 1e-9;

    private DevResourceGrantGameTests() {
    }

    private static Ability momentum() {
        return AbilityRegistry.ABILITIES.get(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "momentum"));
    }

    private static PassiveAbility stride() {
        return (PassiveAbility) AbilityRegistry.ABILITIES.get(
                ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "momentum_stride"));
    }

    private static ServerPlayer playerWith(GameTestHelper helper, Ability... abilities) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "resource_grant_test_player"));
        for (Ability ability : abilities) {
            AbilityAPI.grant(player, TEST_GRANT_SOURCE, ability);
        }
        return player;
    }

    private static OptionalDouble speedModifierDeclaredBy(ServerPlayer player, Ability declaringAbility) {
        String declaringPathSegment = "/" + declaringAbility.getId().getPath() + "/";
        return player.getAttribute(Attributes.MOVEMENT_SPEED).getModifiers().stream()
                .filter(modifier -> modifier.id().getPath().contains(declaringPathSegment))
                .mapToDouble(AttributeModifier::amount)
                .findFirst();
    }

    private static void assertStrideSpeed(GameTestHelper helper, ServerPlayer player, double expected, String context) {
        OptionalDouble actual = speedModifierDeclaredBy(player, stride());
        helper.assertTrue(actual.isPresent() && Math.abs(actual.getAsDouble() - expected) < AMOUNT_TOLERANCE,
                context + ": expected stride speed " + expected + ", got " + actual);
    }

    private static void assertNoStrideSpeed(GameTestHelper helper, ServerPlayer player, String context) {
        helper.assertTrue(speedModifierDeclaredBy(player, stride()).isEmpty(), context + ": stride speed was applied");
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void grantScalesLinearlyWithAnotherAbilitysResource(GameTestHelper helper) {
        ServerPlayer player = playerWith(helper, momentum(), stride());
        AbilityAPI.setResourceValue(player, momentum(), 1);
        assertStrideSpeed(helper, player, MomentumStrideAbility.SPEED_BONUS_AT_ONE_PIP, "1 pip");
        AbilityAPI.setResourceValue(player, momentum(), 4);
        assertStrideSpeed(helper, player, MomentumStrideAbility.SPEED_BONUS_AT_ONE_PIP
                + (MomentumStrideAbility.SPEED_BONUS_AT_FULL - MomentumStrideAbility.SPEED_BONUS_AT_ONE_PIP) * 3 / 9, "4 pips");
        AbilityAPI.setResourceValue(player, momentum(), MOMENTUM_MAX);
        assertStrideSpeed(helper, player, MomentumStrideAbility.SPEED_BONUS_AT_FULL, "full");
        helper.assertTrue(speedModifierDeclaredBy(player, momentum()).isPresent(),
                "the holder's own speed grant was lost alongside the reader's");
        AbilityAPI.setResourceValue(player, momentum(), 0);
        assertNoStrideSpeed(helper, player, "emptied");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void grantNeedsBothTheReaderAndTheHolder(GameTestHelper helper) {
        ServerPlayer holderOnly = playerWith(helper, momentum());
        AbilityAPI.setResourceValue(holderOnly, momentum(), MOMENTUM_MAX);
        assertNoStrideSpeed(helper, holderOnly, "without stride");
        ServerPlayer readerOnly = playerWith(helper, stride());
        AbilityAPI.setResourceValue(readerOnly, momentum(), MOMENTUM_MAX);
        assertNoStrideSpeed(helper, readerOnly, "without momentum");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void grantingTogglingAndRevokingTheReaderUpdatesAtOnce(GameTestHelper helper) {
        ServerPlayer player = playerWith(helper, momentum());
        AbilityAPI.setResourceValue(player, momentum(), MOMENTUM_MAX);
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, stride());
        assertStrideSpeed(helper, player, MomentumStrideAbility.SPEED_BONUS_AT_FULL, "granted at full");
        AbilityAPI.setPassiveEnabled(player, stride(), false);
        assertNoStrideSpeed(helper, player, "toggled off");
        AbilityAPI.setPassiveEnabled(player, stride(), true);
        assertStrideSpeed(helper, player, MomentumStrideAbility.SPEED_BONUS_AT_FULL, "toggled on");
        AbilityAPI.revoke(player, TEST_GRANT_SOURCE, stride());
        assertNoStrideSpeed(helper, player, "reader revoked");
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, stride());
        AbilityAPI.revoke(player, TEST_GRANT_SOURCE, momentum());
        assertNoStrideSpeed(helper, player, "holder revoked");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void decayStepsTheReadersGrantDown(GameTestHelper helper) {
        ServerPlayer player = playerWith(helper, momentum(), stride());
        AbilityAPI.setResourceValue(player, momentum(), MOMENTUM_MAX);
        for (int tick = 0; tick < MOMENTUM_HOLD_TICKS + MOMENTUM_DECAY_INTERVAL_TICKS; tick++) {
            player.tickCount++;
            AbilityAPI.serverTick(player);
        }
        helper.assertTrue(AbilityAPI.getResourceValue(player, momentum()) == MOMENTUM_MAX - 1,
                "momentum did not decay exactly one pip");
        assertStrideSpeed(helper, player, MomentumStrideAbility.SPEED_BONUS_AT_ONE_PIP
                + (MomentumStrideAbility.SPEED_BONUS_AT_FULL - MomentumStrideAbility.SPEED_BONUS_AT_ONE_PIP) * 8 / 9, "after decay");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void configGrantReadingAnUnknownAbilityResolvesToNothing(GameTestHelper helper) {
        AbilityConfig.ResourceAttributeGrantConfig unknown = parseGrant("player_abilities_dev:no_such_ability");
        AbilityConfig.ResourceAttributeGrantConfig known = parseGrant("player_abilities_dev:momentum");
        helper.assertTrue(unknown.resolve(AbilityAPI.MIN_LEVEL).isEmpty(), "grant reading an unknown ability resolved");
        helper.assertTrue(known.resolve(AbilityAPI.MIN_LEVEL).flatMap(grant -> grant.resourceHolder())
                .filter(momentum()::equals).isPresent(), "grant reading momentum did not resolve to momentum");
        helper.succeed();
    }

    private static AbilityConfig.ResourceAttributeGrantConfig parseGrant(String resourceId) {
        String json = "{\"resource\": \"" + resourceId + "\", \"attribute\": \"minecraft:generic.movement_speed\","
                + " \"operation\": \"add_multiplied_base\", \"threshold\": 1, \"amount\": 0.02, \"amount_at_max\": 0.2}";
        return AbilityConfig.ResourceAttributeGrantConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json))
                .getOrThrow();
    }
}

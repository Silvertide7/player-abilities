package net.silvertide.player_abilities.dev;

import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;

import java.util.UUID;

@GameTestHolder(PlayerAbilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DevIndicatorGameTests {
    private static final ResourceLocation TEST_GRANT_SOURCE =
            ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "indicator_test");

    private DevIndicatorGameTests() {
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = "empty")
    public static void indicatorIsHiddenWhenItsAbilityIsRevoked(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "indicator_test_player"));
        Ability ability = AbilityRegistry.ABILITIES.get(DevIndicators.INDICATOR_TEST_ABILITY_ID);
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, ability);
        helper.assertTrue(!AbilityAPI.isIndicatorShown(player, ability), "indicator was shown before being asked for");
        AbilityAPI.showIndicator(player, ability);
        AbilityAPI.showIndicator(player, ability);
        helper.assertTrue(AbilityAPI.isIndicatorShown(player, ability), "indicator was not shown");
        AbilityAPI.revoke(player, TEST_GRANT_SOURCE, ability);
        helper.assertTrue(!AbilityAPI.isIndicatorShown(player, ability), "indicator outlived its ability");
        AbilityAPI.showIndicator(player, ability);
        helper.assertTrue(!AbilityAPI.isIndicatorShown(player, ability), "indicator was shown for an ability not held");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = "empty")
    public static void indicatorOfNonPassiveAbilityIsHiddenWhenRevoked(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "indicator_test_player"));
        Ability ability = AbilityRegistry.ABILITIES.get(
                ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "test_backstab"));
        AbilityAPI.grant(player, TEST_GRANT_SOURCE, ability);
        AbilityAPI.showIndicator(player, ability);
        helper.assertTrue(AbilityAPI.isIndicatorShown(player, ability), "indicator was not shown");
        AbilityAPI.revoke(player, TEST_GRANT_SOURCE, ability);
        helper.assertTrue(!AbilityAPI.isIndicatorShown(player, ability), "indicator outlived its ability");
        helper.succeed();
    }
}

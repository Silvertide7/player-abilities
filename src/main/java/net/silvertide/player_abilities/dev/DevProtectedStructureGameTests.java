package net.silvertide.player_abilities.dev;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.DesertPyramidPiece;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.config.AbilityConfig;
import net.silvertide.structure_shield.api.IStructure;
import net.silvertide.structure_shield.util.ProtectedStructureIndex;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@GameTestHolder(PlayerAbilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DevProtectedStructureGameTests {
    private static final String EMPTY_TEMPLATE = "empty";
    private static final ResourceLocation TEST_GRANT_SOURCE =
            ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "protected_structure_test");
    private static final int TICKS_UNTIL_THE_NEXT_CHECK = 10;
    private static final BlockPos STRUCTURE_CORNER = new BlockPos(3000, 64, 3000);
    private static final BlockPos INSIDE = STRUCTURE_CORNER.offset(5, 5, 5);
    private static final BlockPos OUTSIDE = STRUCTURE_CORNER.offset(-5, 5, -5);
    private static final int LONG_COOLDOWN_TICKS = 400;

    private DevProtectedStructureGameTests() {
    }

    private static Ability devAbility(String path) {
        return AbilityRegistry.ABILITIES.get(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, path));
    }

    private static ActiveAbility survivalFocus() {
        return (ActiveAbility) devAbility("survival_focus");
    }

    private static ServerPlayer survivalPlayerOutsideWith(GameTestHelper helper, Ability... abilities) {
        placeProtectedStructure(helper.getLevel());
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "structure_test_player"));
        player.setGameMode(GameType.SURVIVAL);
        for (Ability ability : abilities) {
            AbilityAPI.grant(player, TEST_GRANT_SOURCE, ability);
        }
        moveAndTick(player, OUTSIDE);
        return player;
    }

    private static void tick(ServerPlayer player, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            player.tickCount++;
            AbilityAPI.serverTick(player);
        }
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void structureEndsAtItsWallsAndOnlyKeepsOutFlaggedAbilities(GameTestHelper helper) {
        ServerPlayer player = survivalPlayerOutsideWith(helper, survivalFocus());
        helper.assertTrue(AbilityAPI.isKeptOutByAStructureAt(player, survivalFocus(), INSIDE), "a flagged ability was let inside");
        helper.assertTrue(!AbilityAPI.isKeptOutByAStructureAt(player, survivalFocus(), OUTSIDE), "a flagged ability was kept out of open ground");
        helper.assertTrue(!AbilityAPI.isKeptOutByAStructureAt(player, devAbility("survival_hide"), INSIDE),
                "an ability flagged only for adventure mode was kept out");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void abilityFlaggedOnlyForAdventureModeStaysOnInsideAStructure(GameTestHelper helper) {
        Ability survivalHide = devAbility("survival_hide");
        ServerPlayer player = survivalPlayerOutsideWith(helper, survivalHide);
        moveAndTick(player, INSIDE);
        helper.assertTrue(!AbilityAPI.isSwitchedOff(player, survivalHide), "the adventure mode flag switched it off inside a structure");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void abilityFlaggedOnlyForStructuresStaysOnInAdventureMode(GameTestHelper helper) {
        Ability countingHide = devAbility("counting_hide_a");
        ServerPlayer player = survivalPlayerOutsideWith(helper, countingHide);
        player.setGameMode(GameType.ADVENTURE);
        moveAndTick(player, OUTSIDE);
        helper.assertTrue(!AbilityAPI.isSwitchedOff(player, countingHide), "the structure flag switched it off in adventure mode");
        moveAndTick(player, INSIDE);
        helper.assertTrue(AbilityAPI.isSwitchedOff(player, countingHide), "an adventure mode player was not restricted inside a structure");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void disabledInProtectedStructuresParsesFromConfig(GameTestHelper helper) {
        AbilityConfig config = AbilityConfig.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"disabled_in_protected_structures\": true}")).getOrThrow();
        helper.assertTrue(config.categoryAndSwitching().disabledInProtectedStructures().equals(Optional.of(true)),
                "disabled_in_protected_structures did not parse");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void castIsRefusedRightAfterSteppingInAndAllowedRightAfterSteppingOut(GameTestHelper helper) {
        ServerPlayer player = survivalPlayerOutsideWith(helper, survivalFocus());
        helper.assertTrue(AbilityAPI.use(player, survivalFocus()), "the ability was refused outside the structure");
        AbilityAPI.cancelUse(player);
        player.moveTo(INSIDE.getCenter());
        helper.assertTrue(!AbilityAPI.use(player, survivalFocus()), "the ability worked right after stepping inside");
        player.moveTo(OUTSIDE.getCenter());
        helper.assertTrue(AbilityAPI.use(player, survivalFocus()), "the ability was refused right after stepping back out");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void useStartedOutsideIsCancelledOnTheNextTickInside(GameTestHelper helper) {
        ServerPlayer player = survivalPlayerOutsideWith(helper, survivalFocus());
        helper.assertTrue(AbilityAPI.use(player, survivalFocus()), "the ability was refused outside the structure");
        player.moveTo(INSIDE.getCenter());
        tick(player, 1);
        helper.assertTrue(AbilityAPI.getActiveUse(player).isEmpty(), "a use carried on inside the structure");
        helper.assertTrue(AbilityAPI.getCooldown(player, survivalFocus()).isEmpty(), "the cancelled use was charged its cooldown");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void cooldownKeepsRunningThroughTheStructure(GameTestHelper helper) {
        ServerPlayer player = survivalPlayerOutsideWith(helper, survivalFocus());
        AbilityAPI.setCooldown(player, survivalFocus(), LONG_COOLDOWN_TICKS);
        moveAndTick(player, INSIDE);
        helper.assertTrue(AbilityAPI.isSwitchedOff(player, survivalFocus()), "the ability stayed on inside the structure");
        moveAndTick(player, OUTSIDE);
        int ticksLeft = AbilityAPI.getCooldown(player, survivalFocus()).orElseThrow().remainingTicks();
        helper.assertTrue(ticksLeft == LONG_COOLDOWN_TICKS - 2 * TICKS_UNTIL_THE_NEXT_CHECK,
                "cooldown after walking through was " + ticksLeft);
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void creativePlayerIsNotRestrictedAndIsRestrictedAgainInSurvival(GameTestHelper helper) {
        ServerPlayer player = survivalPlayerOutsideWith(helper, survivalFocus());
        player.setGameMode(GameType.CREATIVE);
        moveAndTick(player, INSIDE);
        helper.assertTrue(!AbilityAPI.isSwitchedOff(player, survivalFocus()), "a creative player was restricted");
        player.setGameMode(GameType.SURVIVAL);
        moveAndTick(player, INSIDE);
        helper.assertTrue(AbilityAPI.isSwitchedOff(player, survivalFocus()), "a player back in survival was not restricted");
        moveAndTick(player, OUTSIDE);
        helper.assertTrue(!AbilityAPI.isSwitchedOff(player, survivalFocus()), "the ability did not come back outside");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void passivesSwitchOnceEachWayEvenWhenTheirHooksCastAbilities(GameTestHelper helper) {
        SwitchCountingPassiveAbility countingHideA = (SwitchCountingPassiveAbility) devAbility("counting_hide_a");
        SwitchCountingPassiveAbility countingHideB = (SwitchCountingPassiveAbility) devAbility("counting_hide_b");
        ServerPlayer player = survivalPlayerOutsideWith(helper, survivalFocus(), countingHideA, countingHideB);
        moveAndTick(player, INSIDE);
        helper.assertTrue(countingHideA.deactivations(player) == 1 && countingHideB.deactivations(player) == 1,
                "walking in switched the passives off " + countingHideA.deactivations(player) + " and "
                        + countingHideB.deactivations(player) + " times");
        moveAndTick(player, OUTSIDE);
        helper.assertTrue(countingHideA.activations(player) == 2 && countingHideB.activations(player) == 2,
                "after the grant and walking out the passives had been switched on " + countingHideA.activations(player)
                        + " and " + countingHideB.activations(player) + " times");
        helper.succeed();
    }

    private static void moveAndTick(ServerPlayer player, BlockPos pos) {
        player.moveTo(pos.getCenter());
        tick(player, TICKS_UNTIL_THE_NEXT_CHECK);
    }

    private static void placeProtectedStructure(ServerLevel level) {
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .getOrThrow(BuiltinStructures.DESERT_PYRAMID);
        ((IStructure) structure).structureShield$setIsShielded(true);
        DesertPyramidPiece piece = new DesertPyramidPiece(RandomSource.create(0),
                STRUCTURE_CORNER.getX(), STRUCTURE_CORNER.getZ());
        ChunkPos startChunk = new ChunkPos(STRUCTURE_CORNER);
        StructureStart start = new StructureStart(structure, startChunk, 0, new PiecesContainer(List.of(piece)));
        level.getChunk(startChunk.x, startChunk.z).setStartForStructure(structure, start);
        ChunkPos.rangeClosed(startChunk, 2).forEach(chunkPos -> {
            ChunkAccess chunk = level.getChunk(chunkPos.x, chunkPos.z);
            chunk.addReferenceForStructure(structure, startChunk.toLong());
        });
        ProtectedStructureIndex.INSTANCE.clear();
    }
}

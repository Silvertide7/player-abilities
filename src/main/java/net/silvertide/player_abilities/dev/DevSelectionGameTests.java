package net.silvertide.player_abilities.dev;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.selection.SelectionAPI;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.Selection;
import net.silvertide.player_abilities.network.SyncSelectionsPayload;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@GameTestHolder(PlayerAbilities.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DevSelectionGameTests {
    private static final String EMPTY_TEMPLATE = "empty";
    private static final BlockPos FLOOR_POSITION = new BlockPos(1, 1, 1);
    private static final BlockPos ABOVE_FLOOR_POSITION = FLOOR_POSITION.above();
    private static final float LOOKING_STRAIGHT_DOWN_X_ROT = 90f;
    private static final double RANGE_SHORT_OF_THE_FLOOR_BLOCKS = 1;
    private static final float LOOKING_AHEAD_X_ROT = 0f;
    private static final float FACING_SOUTH_Y_ROT = 0f;
    private static final double RANGE_BLOCKS = 16;
    private static final int SHORT_DURATION_TICKS = 5;

    private DevSelectionGameTests() {
    }

    private static ServerPlayer spawnPlayerAboveFloorPositionLookingDown(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "selection_test_player"));
        Vec3 aboveFloor = helper.absoluteVec(Vec3.atBottomCenterOf(ABOVE_FLOOR_POSITION));
        player.moveTo(aboveFloor.x, aboveFloor.y, aboveFloor.z, 0, LOOKING_STRAIGHT_DOWN_X_ROT);
        return player;
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void lookingDownFindsTheBlockAndTheGroundOnTopOfIt(GameTestHelper helper) {
        ServerPlayer player = spawnPlayerAboveFloorPositionLookingDown(helper);
        helper.setBlock(FLOOR_POSITION, Blocks.STONE);
        BlockPos floor = helper.absolutePos(FLOOR_POSITION);
        helper.assertTrue(SelectionAPI.findBlock(player, RANGE_BLOCKS).equals(Optional.of(floor)),
                "block looked at was not found");
        Vec3 ground = SelectionAPI.findGround(player, RANGE_BLOCKS).orElseThrow();
        helper.assertTrue(Math.abs(ground.y - (floor.getY() + 1)) < 1.0e-6, "ground was not the top of the block");
        helper.assertTrue(SelectionAPI.findBlock(player, RANGE_SHORT_OF_THE_FLOOR_BLOCKS).isEmpty(),
                "a block was found out of range");
        helper.assertTrue(SelectionAPI.findGround(player, RANGE_SHORT_OF_THE_FLOOR_BLOCKS).isEmpty(),
                "ground was found out of range");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void lookingAtAnEntityFindsItUnlessABlockIsInTheWay(GameTestHelper helper) {
        ServerPlayer player = spawnPlayerAboveFloorPositionLookingDown(helper);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, FLOOR_POSITION);
        helper.assertTrue(SelectionAPI.findLivingEntity(player, RANGE_BLOCKS).equals(Optional.of(pig)),
                "entity looked at was not found");
        helper.setBlock(ABOVE_FLOOR_POSITION, Blocks.STONE);
        helper.assertTrue(SelectionAPI.findLivingEntity(player, RANGE_BLOCKS).isEmpty(),
                "entity behind a block was found");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void entityWhoseHitboxContainsThePlayersEyesIsFound(GameTestHelper helper) {
        ServerPlayer player = spawnPlayerAboveFloorPositionLookingDown(helper);
        IronGolem golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, ABOVE_FLOOR_POSITION);
        helper.assertTrue(golem.getBoundingBox().contains(player.getEyePosition()), "golem does not overlap the eyes");
        helper.assertTrue(SelectionAPI.findLivingEntity(player, RANGE_BLOCKS).equals(Optional.of(golem)),
                "entity overlapping the eyes was not found");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void lookingAtAWallFindsTheGroundBelowTheHit(GameTestHelper helper) {
        ServerPlayer player = spawnPlayerAboveFloorPositionLookingDown(helper);
        helper.setBlock(FLOOR_POSITION, Blocks.STONE);
        BlockPos floor = helper.absolutePos(FLOOR_POSITION);
        BlockPos wallAtEyeLevelInFrontOfPlayer = BlockPos.containing(player.getEyePosition()).south();
        helper.getLevel().setBlockAndUpdate(wallAtEyeLevelInFrontOfPlayer, Blocks.STONE.defaultBlockState());
        player.setXRot(LOOKING_AHEAD_X_ROT);
        player.setYRot(FACING_SOUTH_Y_ROT);
        player.setYHeadRot(FACING_SOUTH_Y_ROT);
        Vec3 ground = SelectionAPI.findGround(player, RANGE_BLOCKS).orElseThrow();
        helper.assertTrue(Math.abs(ground.y - (floor.getY() + 1)) < 1.0e-6, "ground was not the floor below the wall hit");
        helper.assertTrue(BlockPos.containing(ground).equals(floor.above()), "ground was not beside the wall");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void invalidSelectionsAreRefused(GameTestHelper helper) {
        ServerPlayer player = spawnPlayerAboveFloorPositionLookingDown(helper);
        BlockPos floor = helper.absolutePos(FLOOR_POSITION);
        Pig removedPig = helper.spawnWithNoFreeWill(EntityType.PIG, ABOVE_FLOOR_POSITION);
        removedPig.discard();
        helper.assertTrue(!SelectionAPI.selectEntity(player, DevSelections.ENTITY_KEY, removedPig,
                DevSelections.ENTITY_COLOR_RGB, SelectionAPI.INFINITE_DURATION), "removed entity was selected");
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, ABOVE_FLOOR_POSITION);
        helper.assertTrue(!SelectionAPI.selectEntity(player, DevSelections.ENTITY_KEY, pig, 0f,
                DevSelections.ENTITY_COLOR_RGB, SelectionAPI.INFINITE_DURATION), "zero entity circle radius was accepted");
        helper.assertTrue(!SelectionAPI.selectBlock(player, DevSelections.BLOCK_KEY, floor,
                DevSelections.BLOCK_COLOR_RGB, 0), "zero duration was accepted");
        helper.assertTrue(!SelectionAPI.selectGround(player, DevSelections.GROUND_KEY, Vec3.atBottomCenterOf(floor), 0,
                DevSelections.GROUND_COLOR_RGB, SelectionAPI.INFINITE_DURATION), "zero radius was accepted");
        helper.assertTrue(!SelectionAPI.selectGround(player, DevSelections.GROUND_KEY, Vec3.atBottomCenterOf(floor),
                Float.NaN, DevSelections.GROUND_COLOR_RGB, SelectionAPI.INFINITE_DURATION), "NaN radius was accepted");
        helper.assertTrue(!player.hasData(AbilityAttachments.SELECTION_DATA), "a refused selection left data behind");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void everySelectionKindSurvivesTheNetworkCodec(GameTestHelper helper) {
        List<Selection> selections = List.of(
                new Selection.OfEntity(7, Optional.empty(), DevSelections.ENTITY_COLOR_RGB,
                        SelectionAPI.DEFAULT_CIRCLE_OPACITY),
                new Selection.OfEntity(8, Optional.of(DevSelections.WIDE_ENTITY_CIRCLE_RADIUS_BLOCKS),
                        DevSelections.ENTITY_COLOR_RGB, 0.5f),
                new Selection.OfBlock(new BlockPos(1, -2, 3), DevSelections.BLOCK_COLOR_RGB, 0.75f),
                new Selection.OfGround(new Vec3(1.5, -2.25, 3.125), DevSelections.GROUND_RADIUS_BLOCKS,
                        DevSelections.GROUND_COLOR_RGB, DevSelections.SOLID_GROUND_CIRCLE_OPACITY));
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        SyncSelectionsPayload.STREAM_CODEC.encode(buffer, new SyncSelectionsPayload(selections));
        helper.assertTrue(SyncSelectionsPayload.STREAM_CODEC.decode(buffer).selections().equals(selections),
                "selections changed across the network codec");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void entityCircleRadiusIsStoredAndReplacedByReselecting(GameTestHelper helper) {
        ServerPlayer player = spawnPlayerAboveFloorPositionLookingDown(helper);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, ABOVE_FLOOR_POSITION);
        Selection fittedToHitbox = new Selection.OfEntity(pig.getId(), Optional.empty(), DevSelections.ENTITY_COLOR_RGB,
                SelectionAPI.DEFAULT_CIRCLE_OPACITY);
        Selection wide = new Selection.OfEntity(pig.getId(), Optional.of(DevSelections.WIDE_ENTITY_CIRCLE_RADIUS_BLOCKS),
                DevSelections.ENTITY_COLOR_RGB, SelectionAPI.DEFAULT_CIRCLE_OPACITY);
        SelectionAPI.selectEntity(player, DevSelections.ENTITY_KEY, pig, DevSelections.ENTITY_COLOR_RGB,
                SelectionAPI.INFINITE_DURATION);
        helper.assertTrue(fittedToHitbox.equals(player.getData(AbilityAttachments.SELECTION_DATA)
                .get(DevSelections.ENTITY_KEY)), "selection without a radius was not stored as fitted to the hitbox");
        helper.assertTrue(SelectionAPI.selectEntity(player, DevSelections.ENTITY_KEY, pig,
                DevSelections.WIDE_ENTITY_CIRCLE_RADIUS_BLOCKS, DevSelections.ENTITY_COLOR_RGB,
                SelectionAPI.INFINITE_DURATION), "entity was not selected with a circle radius");
        helper.assertTrue(wide.equals(player.getData(AbilityAttachments.SELECTION_DATA).get(DevSelections.ENTITY_KEY)),
                "reselecting with a circle radius did not replace the selection");
        helper.assertTrue(player.getData(AbilityAttachments.SELECTION_DATA).putAndCheckSelectionChanged(
                DevSelections.ENTITY_KEY, fittedToHitbox, Long.MAX_VALUE), "a changed circle radius was not seen as a change");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void opacityIsStoredAndOnlyZeroToOneIsAccepted(GameTestHelper helper) {
        ServerPlayer player = spawnPlayerAboveFloorPositionLookingDown(helper);
        BlockPos floor = helper.absolutePos(FLOOR_POSITION);
        Vec3 ground = Vec3.atBottomCenterOf(floor.above());
        SelectionAPI.selectBlock(player, DevSelections.BLOCK_KEY, floor, DevSelections.BLOCK_COLOR_RGB,
                SelectionAPI.INFINITE_DURATION);
        helper.assertTrue(new Selection.OfBlock(floor, DevSelections.BLOCK_COLOR_RGB,
                        SelectionAPI.DEFAULT_BLOCK_OUTLINE_OPACITY)
                        .equals(player.getData(AbilityAttachments.SELECTION_DATA).get(DevSelections.BLOCK_KEY)),
                "block selected without an opacity did not get the default outline opacity");
        helper.assertTrue(SelectionAPI.selectGround(player, DevSelections.GROUND_KEY, ground,
                DevSelections.GROUND_RADIUS_BLOCKS, DevSelections.GROUND_COLOR_RGB,
                DevSelections.SOLID_GROUND_CIRCLE_OPACITY, SelectionAPI.INFINITE_DURATION), "ground was not selected");
        Selection solidGround = new Selection.OfGround(ground, DevSelections.GROUND_RADIUS_BLOCKS,
                DevSelections.GROUND_COLOR_RGB, DevSelections.SOLID_GROUND_CIRCLE_OPACITY);
        helper.assertTrue(solidGround.equals(player.getData(AbilityAttachments.SELECTION_DATA)
                .get(DevSelections.GROUND_KEY)), "the given opacity was not stored");
        helper.assertTrue(player.getData(AbilityAttachments.SELECTION_DATA).putAndCheckSelectionChanged(
                        DevSelections.GROUND_KEY, new Selection.OfGround(ground, DevSelections.GROUND_RADIUS_BLOCKS,
                                DevSelections.GROUND_COLOR_RGB, SelectionAPI.DEFAULT_CIRCLE_OPACITY), Long.MAX_VALUE),
                "a changed opacity was not seen as a change");
        helper.assertTrue(!SelectionAPI.selectBlock(player, DevSelections.BLOCK_KEY, floor, DevSelections.BLOCK_COLOR_RGB,
                -0.1f, SelectionAPI.INFINITE_DURATION), "a negative opacity was accepted");
        helper.assertTrue(!SelectionAPI.selectGround(player, DevSelections.GROUND_KEY, ground,
                DevSelections.GROUND_RADIUS_BLOCKS, DevSelections.GROUND_COLOR_RGB, 1.1f, SelectionAPI.INFINITE_DURATION),
                "an opacity above 1 was accepted");
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, ABOVE_FLOOR_POSITION);
        helper.assertTrue(!SelectionAPI.selectEntity(player, DevSelections.ENTITY_KEY, pig, DevSelections.ENTITY_COLOR_RGB,
                Float.NaN, SelectionAPI.INFINITE_DURATION), "a NaN opacity was accepted");
        helper.assertTrue(!SelectionAPI.selectEntity(player, DevSelections.ENTITY_KEY, pig,
                        DevSelections.WIDE_ENTITY_CIRCLE_RADIUS_BLOCKS, DevSelections.ENTITY_COLOR_RGB, 2f,
                        SelectionAPI.INFINITE_DURATION), "an opacity above 1 was accepted with a circle radius");
        helper.assertTrue(SelectionAPI.selectEntity(player, DevSelections.ENTITY_KEY, pig,
                        DevSelections.WIDE_ENTITY_CIRCLE_RADIUS_BLOCKS, DevSelections.ENTITY_COLOR_RGB, 0f,
                        SelectionAPI.INFINITE_DURATION), "an opacity of 0 was refused");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void selectedEntityIsReadBackAndDroppedWhenItIsGone(GameTestHelper helper) {
        ServerPlayer player = spawnPlayerAboveFloorPositionLookingDown(helper);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, ABOVE_FLOOR_POSITION);
        helper.assertTrue(SelectionAPI.selectEntity(player, DevSelections.ENTITY_KEY, pig, DevSelections.ENTITY_COLOR_RGB,
                SelectionAPI.INFINITE_DURATION), "entity was not selected");
        SelectionAPI.serverTick(player);
        helper.assertTrue(SelectionAPI.getSelectedEntity(player, DevSelections.ENTITY_KEY).equals(Optional.of(pig)),
                "selected entity was not read back");
        pig.discard();
        SelectionAPI.serverTick(player);
        helper.assertTrue(!SelectionAPI.hasSelection(player, DevSelections.ENTITY_KEY),
                "selection of a removed entity was kept");
        helper.assertTrue(!player.hasData(AbilityAttachments.SELECTION_DATA), "empty selection data was kept");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void selectingAgainWithTheSameKeyReplacesAndOtherKeysAreKept(GameTestHelper helper) {
        ServerPlayer player = spawnPlayerAboveFloorPositionLookingDown(helper);
        BlockPos floor = helper.absolutePos(FLOOR_POSITION);
        Vec3 ground = Vec3.atBottomCenterOf(floor.above());
        SelectionAPI.selectBlock(player, DevSelections.BLOCK_KEY, floor, DevSelections.BLOCK_COLOR_RGB,
                SelectionAPI.INFINITE_DURATION);
        SelectionAPI.selectBlock(player, DevSelections.GROUND_KEY, floor, DevSelections.BLOCK_COLOR_RGB,
                SelectionAPI.INFINITE_DURATION);
        SelectionAPI.selectGround(player, DevSelections.GROUND_KEY, ground, DevSelections.GROUND_RADIUS_BLOCKS,
                DevSelections.GROUND_COLOR_RGB, SelectionAPI.INFINITE_DURATION);
        helper.assertTrue(SelectionAPI.getSelectedBlock(player, DevSelections.GROUND_KEY).isEmpty(),
                "replaced selection was still read back");
        helper.assertTrue(SelectionAPI.getSelectedGround(player, DevSelections.GROUND_KEY).equals(Optional.of(ground)),
                "replacing selection was not read back");
        helper.assertTrue(SelectionAPI.getSelectedBlock(player, DevSelections.BLOCK_KEY).equals(Optional.of(floor)),
                "selection under another key was lost");
        helper.assertTrue(SelectionAPI.clear(player, DevSelections.GROUND_KEY), "selection was not cleared");
        helper.assertTrue(!SelectionAPI.clear(player, DevSelections.GROUND_KEY), "cleared selection was cleared twice");
        SelectionAPI.clearAll(player);
        helper.assertTrue(!SelectionAPI.hasSelection(player, DevSelections.BLOCK_KEY), "clear all kept a selection");
        helper.succeed();
    }

    @GameTest(templateNamespace = DevAbilities.DEV_NAMESPACE, template = EMPTY_TEMPLATE)
    public static void timedSelectionExpiresAndReselectingExtendsIt(GameTestHelper helper) {
        ServerPlayer player = spawnPlayerAboveFloorPositionLookingDown(helper);
        BlockPos floor = helper.absolutePos(FLOOR_POSITION);
        SelectionAPI.selectBlock(player, DevSelections.BLOCK_KEY, floor, DevSelections.BLOCK_COLOR_RGB,
                SHORT_DURATION_TICKS);
        helper.runAfterDelay(SHORT_DURATION_TICKS - 1, () -> {
            SelectionAPI.serverTick(player);
            helper.assertTrue(SelectionAPI.hasSelection(player, DevSelections.BLOCK_KEY), "selection expired early");
            SelectionAPI.selectBlock(player, DevSelections.BLOCK_KEY, floor, DevSelections.BLOCK_COLOR_RGB,
                    SHORT_DURATION_TICKS);
        });
        helper.runAfterDelay(SHORT_DURATION_TICKS + 1, () -> {
            SelectionAPI.serverTick(player);
            helper.assertTrue(SelectionAPI.hasSelection(player, DevSelections.BLOCK_KEY),
                    "reselecting did not extend the selection");
        });
        helper.runAfterDelay(2 * SHORT_DURATION_TICKS, () -> {
            SelectionAPI.serverTick(player);
            helper.assertTrue(!SelectionAPI.hasSelection(player, DevSelections.BLOCK_KEY), "selection did not expire");
            helper.succeed();
        });
    }
}

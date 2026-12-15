package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.selection.SelectionAPI;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID)
public final class DevSelections {
    static final ResourceLocation ENTITY_KEY = ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "entity");
    static final ResourceLocation BLOCK_KEY = ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "block");
    static final ResourceLocation GROUND_KEY = ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "ground");
    static final int ENTITY_COLOR_RGB = 0xFF4040;
    static final int BLOCK_COLOR_RGB = 0xFFD040;
    static final int GROUND_COLOR_RGB = 0x40C0FF;
    static final float GROUND_RADIUS_BLOCKS = 1.5f;
    static final float WIDE_ENTITY_CIRCLE_RADIUS_BLOCKS = 3f;
    static final float SOLID_GROUND_CIRCLE_OPACITY = 0.6f;
    private static final double RANGE_BLOCKS = 24;
    private static final int GROUND_DURATION_TICKS = 200;

    private DevSelections() {
    }

    private static void selectEntityWithAWideCircleWhenSneaking(ServerPlayer player, LivingEntity target) {
        if (player.isShiftKeyDown()) {
            SelectionAPI.selectEntity(player, ENTITY_KEY, target, WIDE_ENTITY_CIRCLE_RADIUS_BLOCKS, ENTITY_COLOR_RGB,
                    SelectionAPI.INFINITE_DURATION);
        } else {
            SelectionAPI.selectEntity(player, ENTITY_KEY, target, ENTITY_COLOR_RGB, SelectionAPI.INFINITE_DURATION);
        }
    }

    private static float groundCircleOpacity(ServerPlayer player) {
        return player.isShiftKeyDown() ? SOLID_GROUND_CIRCLE_OPACITY : SelectionAPI.DEFAULT_CIRCLE_OPACITY;
    }

    @SubscribeEvent
    public static void onUseSelectionItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack usedItem = event.getItemStack();
        if (usedItem.is(Items.AMETHYST_SHARD)) {
            SelectionAPI.findLivingEntity(player, RANGE_BLOCKS).ifPresentOrElse(
                    target -> selectEntityWithAWideCircleWhenSneaking(player, target),
                    () -> SelectionAPI.clear(player, ENTITY_KEY));
        } else if (usedItem.is(Items.FLINT)) {
            SelectionAPI.findBlock(player, RANGE_BLOCKS).ifPresentOrElse(
                    blockPos -> SelectionAPI.selectBlock(player, BLOCK_KEY, blockPos, BLOCK_COLOR_RGB,
                            SelectionAPI.INFINITE_DURATION),
                    () -> SelectionAPI.clear(player, BLOCK_KEY));
        } else if (usedItem.is(Items.FEATHER)) {
            SelectionAPI.findGround(player, RANGE_BLOCKS).ifPresentOrElse(
                    groundPosition -> SelectionAPI.selectGround(player, GROUND_KEY, groundPosition,
                            GROUND_RADIUS_BLOCKS, GROUND_COLOR_RGB, groundCircleOpacity(player), GROUND_DURATION_TICKS),
                    () -> SelectionAPI.clear(player, GROUND_KEY));
        }
    }
}

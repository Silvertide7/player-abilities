package net.silvertide.player_abilities.dev;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityAPI;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID)
public final class DevMessages {
    private DevMessages() {
    }

    @SubscribeEvent
    public static void onUsePaper(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getItemStack().is(Items.PAPER)) {
            return;
        }
        AbilityAPI.showMessage(player, Component.literal("+10 Grit ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal("Survey complete").withStyle(ChatFormatting.WHITE)));
        if (player.isShiftKeyDown()) {
            AbilityAPI.showMessage(player, Component.literal("Swift Step activated"), 0x55FFFF, 200);
            AbilityAPI.showMessage(player, Component.literal("Not enough Grit"), 0xFF5555, 20);
        }
    }
}

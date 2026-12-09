package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID)
public final class DevIndicators {
    static final ResourceLocation INDICATOR_TEST_ABILITY_ID =
            ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "swift_step");

    private DevIndicators() {
    }

    @SubscribeEvent
    public static void onUseIndicatorItem(PlayerInteractEvent.RightClickItem event) {
        Ability ability = AbilityRegistry.ABILITIES.get(INDICATOR_TEST_ABILITY_ID);
        if (!(event.getEntity() instanceof ServerPlayer player) || ability == null
                || !event.getItemStack().is(Items.FEATHER)) {
            return;
        }
        if (AbilityAPI.isIndicatorShown(player, ability)) {
            AbilityAPI.hideIndicator(player, ability);
        } else {
            AbilityAPI.showIndicator(player, ability);
        }
    }
}

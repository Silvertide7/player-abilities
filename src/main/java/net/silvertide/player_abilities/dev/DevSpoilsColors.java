package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.ResourceBarSegment;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID)
public final class DevSpoilsColors {
    private static final int GOLD_ARGB = 0xFFFFC830;
    private static final int EMERALD_ARGB = 0xFF30D060;
    private static final int DIAMOND_ARGB = 0xFF40C8FF;
    private static final int SPOILS_GAINED_PER_USE = 100;
    private static final Map<UUID, Map<Integer, Integer>> SPOILS_GAINED_BY_COLOR = new HashMap<>();

    private DevSpoilsColors() {
    }

    @SubscribeEvent
    public static void onUseSpoilsItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack usedItem = event.getItemStack();
        if (usedItem.is(Items.GOLD_NUGGET)) {
            gainSpoilsOfColor(player, GOLD_ARGB);
        } else if (usedItem.is(Items.EMERALD)) {
            gainSpoilsOfColor(player, EMERALD_ARGB);
        } else if (usedItem.is(Items.DIAMOND)) {
            gainSpoilsOfColor(player, DIAMOND_ARGB);
        }
    }

    private static void gainSpoilsOfColor(ServerPlayer player, int colorArgb) {
        Ability spoils = AbilityRegistry.ABILITIES.get(
                ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "spoils"));
        int spoilsBefore = AbilityAPI.getResourceValue(player, spoils);
        int spoilsGained = AbilityAPI.addResourceValue(player, spoils, SPOILS_GAINED_PER_USE) - spoilsBefore;
        Map<Integer, Integer> gainedByColor =
                SPOILS_GAINED_BY_COLOR.computeIfAbsent(player.getUUID(), playerId -> new LinkedHashMap<>());
        if (spoilsBefore == 0) {
            gainedByColor.clear();
        }
        gainedByColor.merge(colorArgb, spoilsGained, Integer::sum);
        AbilityAPI.setResourceBarSegments(player, spoils, gainedByColor.entrySet().stream()
                .map(gained -> new ResourceBarSegment(gained.getKey(), gained.getValue())).toList());
    }
}

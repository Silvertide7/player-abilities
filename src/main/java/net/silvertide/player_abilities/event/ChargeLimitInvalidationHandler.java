package net.silvertide.player_abilities.event;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityAPI;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID)
public final class ChargeLimitInvalidationHandler {
    private ChargeLimitInvalidationHandler() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void markStaleIfAttributesChangedSinceLastTick(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player
                && !player.getAttributes().getAttributesToUpdate().isEmpty()) {
            AbilityAPI.markChargeLimitsStale(player);
        }
    }

    @SubscribeEvent
    public static void onEffectAdded(MobEffectEvent.Added event) {
        markStaleIfServerPlayer(event.getEntity());
    }

    @SubscribeEvent
    public static void onEffectRemoved(MobEffectEvent.Remove event) {
        markStaleIfServerPlayer(event.getEntity());
    }

    @SubscribeEvent
    public static void onEffectExpired(MobEffectEvent.Expired event) {
        markStaleIfServerPlayer(event.getEntity());
    }

    @SubscribeEvent
    public static void onEquipmentChanged(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !onlyDurabilityOrCountChanged(event.getFrom(), event.getTo())) {
            AbilityAPI.markChargeLimitsStale(player);
        }
    }

    private static boolean onlyDurabilityOrCountChanged(ItemStack from, ItemStack to) {
        return ItemStack.isSameItem(from, to)
                && from.getComponentsPatch().forget(type -> type == DataComponents.DAMAGE)
                .equals(to.getComponentsPatch().forget(type -> type == DataComponents.DAMAGE));
    }

    private static void markStaleIfServerPlayer(Entity entity) {
        if (entity instanceof ServerPlayer player) {
            AbilityAPI.markChargeLimitsStale(player);
        }
    }
}

package net.silvertide.player_abilities.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.shield.ShieldAPI;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.network.ShieldSync;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID)
public final class ShieldEventHandler {
    private ShieldEventHandler() {
    }

    private static boolean isShieldedOnServer(LivingEntity entity) {
        return !entity.level().isClientSide && entity.hasData(AbilityAttachments.SHIELD_DATA);
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof LivingEntity livingEntity && isShieldedOnServer(livingEntity)) {
            ShieldAPI.serverTick(livingEntity);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDamageAfterReductions(LivingDamageEvent.Pre event) {
        if (event.getNewDamage() > 0 && isShieldedOnServer(event.getEntity())) {
            event.setNewDamage(ShieldAPI.absorbDamage(event.getEntity(), event.getSource(), event.getNewDamage()));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (isShieldedOnServer(event.getEntity())) {
            ShieldAPI.endAllOnDeath(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onPlayerReplacedWithoutDeath(PlayerEvent.Clone event) {
        if (!event.isWasDeath() && !event.getEntity().level().isClientSide) {
            ShieldAPI.moveAllToReplacement(event.getOriginal(), event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onConverted(LivingConversionEvent.Post event) {
        if (isShieldedOnServer(event.getEntity())) {
            ShieldAPI.moveAllToReplacement(event.getEntity(), event.getOutcome());
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ShieldSync.syncIfAny(player);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ShieldSync.syncIfAny(player);
        }
    }
}

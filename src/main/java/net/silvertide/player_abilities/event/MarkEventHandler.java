package net.silvertide.player_abilities.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.mark.MarkAPI;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.network.MarkSync;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID)
public final class MarkEventHandler {
    private MarkEventHandler() {
    }

    private static boolean isMarkedOnServer(LivingEntity entity) {
        return !entity.level().isClientSide && entity.hasData(AbilityAttachments.MARK_DATA);
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof LivingEntity livingEntity && isMarkedOnServer(livingEntity)) {
            MarkAPI.serverTick(livingEntity);
        }
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (isMarkedOnServer(event.getEntity())) {
            event.setAmount(MarkAPI.modifyIncomingDamage(event.getEntity(), event.getSource(), event.getAmount()));
        }
    }

    @SubscribeEvent
    public static void onDamageTaken(LivingDamageEvent.Post event) {
        if (event.getNewDamage() > 0 && isMarkedOnServer(event.getEntity())) {
            MarkAPI.notifyDamageTaken(event.getEntity(), event.getSource(), event.getNewDamage());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (isMarkedOnServer(event.getEntity())) {
            MarkAPI.notifyDeathThenEndAll(event.getEntity(), event.getSource());
        }
    }

    @SubscribeEvent
    public static void onLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof LivingEntity livingEntity && isMarkedOnServer(livingEntity)) {
            MarkAPI.discardAllWithoutEnding(livingEntity);
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof LivingEntity trackedEntity
                && event.getEntity() instanceof ServerPlayer viewer
                && trackedEntity.hasData(AbilityAttachments.MARK_DATA)) {
            MarkSync.syncTo(trackedEntity, viewer);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        MarkAPI.clearTargetLimitTracking();
        MarkSync.clearPendingSyncs();
    }
}

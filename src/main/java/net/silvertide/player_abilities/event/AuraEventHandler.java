package net.silvertide.player_abilities.event;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.aura.AuraAPI;
import net.silvertide.player_abilities.api.aura.AuraEndReason;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.network.AuraSync;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID)
public final class AuraEventHandler {
    private AuraEventHandler() {
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer owner && owner.hasData(AbilityAttachments.AURA_DATA)) {
            AuraAPI.serverTick(owner);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer owner && owner.hasData(AbilityAttachments.AURA_DATA)) {
            AuraAPI.endAll(owner, AuraEndReason.OWNER_DIED);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer owner && owner.hasData(AbilityAttachments.AURA_DATA)) {
            AuraAPI.endAll(owner, AuraEndReason.OWNER_LOGGED_OUT);
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof ServerPlayer replacedOwner
                && replacedOwner.hasData(AbilityAttachments.AURA_DATA)) {
            AuraAPI.endAll(replacedOwner, AuraEndReason.OWNER_RESPAWNED);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer owner) {
            AuraSync.syncToOwner(owner);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer owner) {
            AuraSync.syncToOwner(owner);
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer owner && event.getEntity() instanceof ServerPlayer viewer) {
            AuraSync.syncToOtherPlayer(owner, viewer);
        }
    }
}

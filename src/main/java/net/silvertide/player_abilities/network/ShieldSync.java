package net.silvertide.player_abilities.network;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.silvertide.player_abilities.api.shield.Shield;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.ShieldData;

import java.util.List;

public final class ShieldSync {
    private ShieldSync() {
    }

    public static void syncIfShownOnHud(LivingEntity target, Shield changedShield) {
        if (changedShield.showsOnHud()) {
            sync(target);
        }
    }

    public static void sync(LivingEntity target) {
        if (target instanceof ServerPlayer shieldedPlayer) {
            PacketDistributor.sendToPlayer(shieldedPlayer, payloadOfShieldsShownOnHud(shieldedPlayer));
        }
    }

    public static void syncIfAny(ServerPlayer shieldedPlayer) {
        SyncShieldsPayload payload = payloadOfShieldsShownOnHud(shieldedPlayer);
        if (!payload.shields().isEmpty()) {
            PacketDistributor.sendToPlayer(shieldedPlayer, payload);
        }
    }

    private static SyncShieldsPayload payloadOfShieldsShownOnHud(ServerPlayer shieldedPlayer) {
        List<SyncShieldsPayload.SyncedShield> shownShields = shieldedPlayer.getExistingData(AbilityAttachments.SHIELD_DATA)
                .map(ShieldData::snapshot)
                .orElse(List.of())
                .stream()
                .filter(activeShield -> activeShield.getShield().showsOnHud())
                .map(activeShield -> new SyncShieldsPayload.SyncedShield(activeShield.getShield().getId(),
                        activeShield.getApplierId(), activeShield.getAmount(), activeShield.getMaxAmount(),
                        activeShield.getRemainingTicks()))
                .toList();
        return new SyncShieldsPayload(shownShields);
    }
}

package net.silvertide.player_abilities.network;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.silvertide.player_abilities.api.aura.Aura;
import net.silvertide.player_abilities.api.aura.AuraVisibility;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.AuraData;

import java.util.List;
import java.util.function.Predicate;

public final class AuraSync {
    private static final Predicate<Aura> KNOWN_TO_OWNER_CLIENT =
            aura -> aura.showsOnHud() || aura.getRingVisibility() != AuraVisibility.NONE;
    private static final Predicate<Aura> KNOWN_TO_OTHER_CLIENTS =
            aura -> aura.getRingVisibility() == AuraVisibility.EVERYONE;

    private AuraSync() {
    }

    public static void syncChangedAura(ServerPlayer owner, Aura changedAura) {
        if (KNOWN_TO_OWNER_CLIENT.test(changedAura)) {
            PacketDistributor.sendToPlayer(owner, payloadOfAuras(owner, KNOWN_TO_OWNER_CLIENT));
        }
        if (KNOWN_TO_OTHER_CLIENTS.test(changedAura)) {
            PacketDistributor.sendToPlayersTrackingEntity(owner, payloadOfAuras(owner, KNOWN_TO_OTHER_CLIENTS));
        }
    }

    public static void syncToOwner(ServerPlayer owner) {
        SyncAurasPayload payload = payloadOfAuras(owner, KNOWN_TO_OWNER_CLIENT);
        if (!payload.auras().isEmpty()) {
            PacketDistributor.sendToPlayer(owner, payload);
        }
    }

    public static void syncToOtherPlayer(ServerPlayer owner, ServerPlayer viewer) {
        SyncAurasPayload payload = payloadOfAuras(owner, KNOWN_TO_OTHER_CLIENTS);
        if (!payload.auras().isEmpty()) {
            PacketDistributor.sendToPlayer(viewer, payload);
        }
    }

    private static SyncAurasPayload payloadOfAuras(ServerPlayer owner, Predicate<Aura> isKnownToClient) {
        List<SyncAurasPayload.SyncedAura> knownAuras = owner.getExistingData(AbilityAttachments.AURA_DATA)
                .map(AuraData::snapshot)
                .orElse(List.of())
                .stream()
                .filter(activeAura -> isKnownToClient.test(activeAura.getAura()))
                .map(activeAura -> new SyncAurasPayload.SyncedAura(activeAura.getAura().getId(), activeAura.getLevel(),
                        activeAura.getRemainingTicks()))
                .toList();
        return new SyncAurasPayload(owner.getId(), knownAuras);
    }
}

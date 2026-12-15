package net.silvertide.player_abilities.network;

import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.mark.Mark;
import net.silvertide.player_abilities.api.mark.MarkVisibility;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.ActiveMark;
import net.silvertide.player_abilities.data.MarkData;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID)
public final class MarkSync {
    private static final Set<LivingEntity> TARGETS_WITH_UNSYNCED_CHANGES = new LinkedHashSet<>();

    private MarkSync() {
    }

    public static void markDirty(LivingEntity target) {
        TARGETS_WITH_UNSYNCED_CHANGES.add(target);
    }

    public static void clearPendingSyncs() {
        TARGETS_WITH_UNSYNCED_CHANGES.clear();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (TARGETS_WITH_UNSYNCED_CHANGES.isEmpty()) {
            return;
        }
        List<LivingEntity> targets = List.copyOf(TARGETS_WITH_UNSYNCED_CHANGES);
        TARGETS_WITH_UNSYNCED_CHANGES.clear();
        for (LivingEntity target : targets) {
            if (target.level() instanceof ServerLevel serverLevel) {
                double trackingRangeBlocks = target.getType().clientTrackingRange() * SectionPos.SECTION_SIZE;
                for (ServerPlayer viewer : serverLevel.getChunkSource().chunkMap.getPlayers(target.chunkPosition(), false)) {
                    if (isWithinHorizontalRange(viewer, target, trackingRangeBlocks)) {
                        syncTo(target, viewer);
                    }
                }
            }
        }
    }

    public static void syncTo(LivingEntity target, ServerPlayer viewer) {
        List<SyncMarksPayload.SyncedMark> marksVisibleToViewer = target.getExistingData(AbilityAttachments.MARK_DATA)
                .map(MarkData::snapshot)
                .orElse(List.of())
                .stream()
                .filter(activeMark -> isSyncedTo(activeMark, viewer))
                .map(activeMark -> new SyncMarksPayload.SyncedMark(activeMark.getMark().getId(),
                        activeMark.getApplierId(), activeMark.getLevel(), activeMark.getStacks(),
                        activeMark.getTotalTicks(), activeMark.getRemainingTicks()))
                .toList();
        PacketDistributor.sendToPlayer(viewer, new SyncMarksPayload(target.getId(), marksVisibleToViewer));
    }

    private static boolean isWithinHorizontalRange(ServerPlayer viewer, LivingEntity target, double rangeBlocks) {
        double deltaX = viewer.getX() - target.getX();
        double deltaZ = viewer.getZ() - target.getZ();
        return deltaX * deltaX + deltaZ * deltaZ <= rangeBlocks * rangeBlocks;
    }

    private static boolean isSyncedTo(ActiveMark activeMark, ServerPlayer viewer) {
        Mark mark = activeMark.getMark();
        return activeMark.isAppliedBy(viewer)
                || mark.getOutlineVisibility() == MarkVisibility.EVERYONE
                || mark.getParticleVisibility() == MarkVisibility.EVERYONE;
    }
}

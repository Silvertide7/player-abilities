package net.silvertide.player_abilities.dev;

import net.minecraft.server.level.ServerPlayer;
import net.silvertide.player_abilities.api.AbilityTrigger;
import net.silvertide.player_abilities.api.PlayerTriggers;
import net.silvertide.player_abilities.api.TriggeredAbility;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class RecordingTriggerAbility extends TriggeredAbility<Float> {
    public static final int MAX_LEVEL = 3;

    public record LevelChange(int oldLevel, int newLevel) {
    }

    private final Map<UUID, Float> lastFallDistanceByPlayer = new HashMap<>();
    private final Map<UUID, List<LevelChange>> levelChangesByPlayer = new HashMap<>();

    @Override
    public AbilityTrigger<Float> getTrigger() {
        return PlayerTriggers.FALL;
    }

    @Override
    public int getMaxLevel() {
        return MAX_LEVEL;
    }

    @Override
    public int getCooldownTicks(int level) {
        return 0;
    }

    @Override
    public void onTrigger(ServerPlayer player, int level, @Nullable Float fallDistance) {
        lastFallDistanceByPlayer.put(player.getUUID(), fallDistance);
    }

    @Override
    public void onLevelChanged(ServerPlayer player, int oldLevel, int newLevel) {
        levelChangesByPlayer.computeIfAbsent(player.getUUID(), playerId -> new ArrayList<>())
                .add(new LevelChange(oldLevel, newLevel));
    }

    @Nullable
    public Float lastFallDistance(ServerPlayer player) {
        return lastFallDistanceByPlayer.get(player.getUUID());
    }

    public List<LevelChange> levelChanges(ServerPlayer player) {
        return levelChangesByPlayer.getOrDefault(player.getUUID(), List.of());
    }
}

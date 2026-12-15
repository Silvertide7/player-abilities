package net.silvertide.player_abilities.data;

import net.silvertide.player_abilities.api.mark.Mark;
import net.silvertide.player_abilities.api.mark.MarkScope;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class MarkData {
    private static final UUID SHARED_OR_APPLIERLESS_KEY = new UUID(0L, 0L);

    private record MarkKey(Mark mark, UUID applierKey) {
    }

    private final Map<MarkKey, ActiveMark> marksByKey = new LinkedHashMap<>();
    private final Collection<ActiveMark> readOnlyMarks = Collections.unmodifiableCollection(marksByKey.values());

    private static MarkKey keyFor(Mark mark, @Nullable UUID applierId) {
        boolean hasOwnInstancePerApplier = mark.getScope() == MarkScope.PER_APPLIER && applierId != null;
        return new MarkKey(mark, hasOwnInstancePerApplier ? applierId : SHARED_OR_APPLIERLESS_KEY);
    }

    private static MarkKey keyFor(ActiveMark activeMark) {
        return keyFor(activeMark.getMark(), activeMark.getApplierIdOrNull());
    }

    @Nullable
    public ActiveMark get(Mark mark, @Nullable UUID applierId) {
        return marksByKey.get(keyFor(mark, applierId));
    }

    public void put(ActiveMark activeMark) {
        marksByKey.put(keyFor(activeMark), activeMark);
    }

    public boolean removeIfCurrent(ActiveMark activeMark) {
        return marksByKey.remove(keyFor(activeMark), activeMark);
    }

    public boolean isCurrent(ActiveMark activeMark) {
        return marksByKey.get(keyFor(activeMark)) == activeMark;
    }

    public boolean hasAny(Mark mark) {
        return marksByKey.values().stream().anyMatch(activeMark -> activeMark.getMark() == mark);
    }

    public boolean isEmpty() {
        return marksByKey.isEmpty();
    }

    public Collection<ActiveMark> readOnlyView() {
        return readOnlyMarks;
    }

    public List<ActiveMark> snapshot() {
        return List.copyOf(marksByKey.values());
    }

    public void replaceSynced(Collection<ActiveMark> syncedMarks) {
        marksByKey.clear();
        syncedMarks.forEach(this::put);
    }

    public void tickClient() {
        marksByKey.values().forEach(ActiveMark::tickDownOnClient);
    }
}

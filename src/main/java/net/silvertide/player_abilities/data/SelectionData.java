package net.silvertide.player_abilities.data;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

public final class SelectionData {
    private record TimedSelection(Selection selection, long expiryGameTime) {
    }

    private final Map<ResourceLocation, TimedSelection> timedSelectionsByKey = new LinkedHashMap<>();

    @Nullable
    public Selection get(ResourceLocation key) {
        TimedSelection timedSelection = timedSelectionsByKey.get(key);
        return timedSelection == null ? null : timedSelection.selection();
    }

    public boolean putAndCheckSelectionChanged(ResourceLocation key, Selection selection, long expiryGameTime) {
        TimedSelection replaced = timedSelectionsByKey.put(key, new TimedSelection(selection, expiryGameTime));
        return replaced == null || !replaced.selection().equals(selection);
    }

    public boolean remove(ResourceLocation key) {
        return timedSelectionsByKey.remove(key) != null;
    }

    public boolean removeIf(BiPredicate<Selection, Long> shouldRemoveSelectionWithExpiryGameTime) {
        return timedSelectionsByKey.values().removeIf(timedSelection -> shouldRemoveSelectionWithExpiryGameTime
                .test(timedSelection.selection(), timedSelection.expiryGameTime()));
    }

    public boolean isEmpty() {
        return timedSelectionsByKey.isEmpty();
    }

    public List<Selection> selections() {
        return timedSelectionsByKey.values().stream().map(TimedSelection::selection).toList();
    }
}

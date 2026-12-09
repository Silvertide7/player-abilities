package net.silvertide.player_abilities.data;

import net.silvertide.player_abilities.api.aura.Aura;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AuraData {
    private final Map<Aura, ActiveAura> aurasByType = new LinkedHashMap<>();
    private final Collection<ActiveAura> aurasView = Collections.unmodifiableCollection(aurasByType.values());

    @Nullable
    public ActiveAura get(Aura aura) {
        return aurasByType.get(aura);
    }

    public void put(ActiveAura activeAura) {
        aurasByType.put(activeAura.getAura(), activeAura);
    }

    public boolean removeIfCurrent(ActiveAura activeAura) {
        return aurasByType.remove(activeAura.getAura(), activeAura);
    }

    public boolean isCurrent(ActiveAura activeAura) {
        return aurasByType.get(activeAura.getAura()) == activeAura;
    }

    public boolean isEmpty() {
        return aurasByType.isEmpty();
    }

    public Collection<ActiveAura> view() {
        return aurasView;
    }

    public List<ActiveAura> snapshot() {
        return List.copyOf(aurasByType.values());
    }

    public void replaceSynced(Collection<ActiveAura> syncedAuras) {
        aurasByType.clear();
        syncedAuras.forEach(this::put);
    }

    public void tickClient() {
        aurasByType.values().forEach(ActiveAura::tickDownOnClient);
    }
}

package net.silvertide.player_abilities.data;

import net.silvertide.player_abilities.api.mark.MarkScope;
import net.silvertide.player_abilities.api.shield.Shield;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ShieldData {
    private static final UUID SHARED_OR_APPLIERLESS_KEY = new UUID(0L, 0L);

    private record ShieldKey(Shield shield, UUID applierKey) {
    }

    private final Map<ShieldKey, ActiveShield> shieldsByKey = new LinkedHashMap<>();
    private final Collection<ActiveShield> shieldsView = Collections.unmodifiableCollection(shieldsByKey.values());

    private static ShieldKey keyFor(Shield shield, @Nullable UUID applierId) {
        boolean hasOwnInstancePerApplier = shield.getScope() == MarkScope.PER_APPLIER && applierId != null;
        return new ShieldKey(shield, hasOwnInstancePerApplier ? applierId : SHARED_OR_APPLIERLESS_KEY);
    }

    private static ShieldKey keyFor(ActiveShield activeShield) {
        return keyFor(activeShield.getShield(), activeShield.getApplierIdOrNull());
    }

    @Nullable
    public ActiveShield get(Shield shield, @Nullable UUID applierId) {
        return shieldsByKey.get(keyFor(shield, applierId));
    }

    public void put(ActiveShield activeShield) {
        shieldsByKey.put(keyFor(activeShield), activeShield);
    }

    public boolean removeIfCurrent(ActiveShield activeShield) {
        return shieldsByKey.remove(keyFor(activeShield), activeShield);
    }

    public boolean isCurrent(ActiveShield activeShield) {
        return shieldsByKey.get(keyFor(activeShield)) == activeShield;
    }

    public boolean hasAny(Shield shield) {
        return shieldsByKey.values().stream().anyMatch(activeShield -> activeShield.getShield() == shield);
    }

    public boolean isEmpty() {
        return shieldsByKey.isEmpty();
    }

    public Collection<ActiveShield> view() {
        return shieldsView;
    }

    public List<ActiveShield> snapshot() {
        return List.copyOf(shieldsByKey.values());
    }

    public void replaceSynced(Collection<ActiveShield> syncedShields) {
        shieldsByKey.clear();
        syncedShields.forEach(this::put);
    }

    public void tickClient() {
        shieldsByKey.values().forEach(ActiveShield::tickDownOnClient);
    }
}

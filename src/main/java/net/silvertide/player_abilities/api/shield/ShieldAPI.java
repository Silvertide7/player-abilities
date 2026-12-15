package net.silvertide.player_abilities.api.shield;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.shield.event.ShieldApplyEvent;
import net.silvertide.player_abilities.api.shield.event.ShieldEndedEvent;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.ActiveShield;
import net.silvertide.player_abilities.data.ShieldData;
import net.silvertide.player_abilities.network.ShieldSync;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.jetbrains.annotations.ApiStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class ShieldAPI {
    public static final int INFINITE_DURATION = -1;

    private static final int ABSORB_PARTICLE_COUNT = 6;
    private static final float ABSORB_PARTICLE_SCALE = 1.0f;

    private ShieldAPI() {
    }

    public static boolean apply(LivingEntity target, Shield shield, @Nullable LivingEntity applier,
                                float requestedAmount, int requestedDurationTicks, int requestedLevel) {
        if (shield.getId() == null) {
            throw new IllegalArgumentException("Cannot apply a shield that is not registered: " + shield);
        }
        if (target.level().isClientSide || !target.isAlive() || !target.isAddedToLevel()
                || !isValidDuration(requestedDurationTicks) || !isValidAmount(requestedAmount)) {
            return false;
        }
        ShieldApplyEvent applyEvent = NeoForge.EVENT_BUS.post(new ShieldApplyEvent(target, shield, applier,
                findActive(target, shield, applier) != null, requestedAmount, requestedDurationTicks, requestedLevel));
        float amount = applyEvent.getAmount();
        int durationTicks = applyEvent.getDurationTicks();
        if (applyEvent.isCanceled() || !isValidDuration(durationTicks) || !isValidAmount(amount)) {
            return false;
        }
        UUID applierId = applier == null ? null : applier.getUUID();
        int clampedLevel = Math.max(AbilityAPI.MIN_LEVEL, applyEvent.getLevel());
        ShieldData shieldData = target.getData(AbilityAttachments.SHIELD_DATA);
        ActiveShield existing = shieldData.get(shield, applierId);
        if (existing != null) {
            existing.refreshWithoutShorteningOrWeakening(applierId, clampedLevel, amount, durationTicks);
            ShieldSync.syncIfShownOnHud(target, shield);
            return true;
        }
        ActiveShield created = new ActiveShield(shield, applierId, clampedLevel, amount, amount, durationTicks,
                durationTicks);
        shieldData.put(created);
        ShieldSync.syncIfShownOnHud(target, shield);
        runHook(shield, "onApplied", () -> shield.onApplied(target, created));
        return true;
    }

    private static boolean isValidDuration(int durationTicks) {
        return durationTicks > 0 || durationTicks == INFINITE_DURATION;
    }

    private static boolean isValidAmount(float amount) {
        return Float.isFinite(amount) && amount > 0;
    }

    public static boolean remove(LivingEntity target, Shield shield, @Nullable Entity applier) {
        ActiveShield activeShield = findActive(target, shield, applier);
        return activeShield != null && !target.level().isClientSide && end(target, activeShield, ShieldEndReason.REMOVED);
    }

    public static boolean remove(LivingEntity target, ShieldInstance instance) {
        return instance instanceof ActiveShield activeShield && !target.level().isClientSide
                && end(target, activeShield, ShieldEndReason.REMOVED);
    }

    public static boolean hasShield(LivingEntity entity, Shield shield) {
        return entity.getExistingData(AbilityAttachments.SHIELD_DATA)
                .map(shieldData -> shieldData.hasAny(shield))
                .orElse(false);
    }

    public static Optional<ShieldInstance> getShield(LivingEntity entity, Shield shield, @Nullable Entity applier) {
        return Optional.ofNullable(findActive(entity, shield, applier));
    }

    public static List<ShieldInstance> getShields(LivingEntity entity) {
        return List.copyOf(activeShields(entity));
    }

    public static float getTotalAbsorb(LivingEntity entity) {
        float totalAbsorb = 0;
        for (ActiveShield activeShield : activeShields(entity)) {
            totalAbsorb += activeShield.getAmount();
        }
        return totalAbsorb;
    }

    @ApiStatus.Internal
    public static void serverTick(LivingEntity target) {
        for (ActiveShield activeShield : activeShields(target)) {
            if (isCurrent(target, activeShield) && activeShield.tickDownAndCheckExpired()) {
                end(target, activeShield, ShieldEndReason.EXPIRED);
            }
        }
    }

    @ApiStatus.Internal
    public static float absorbDamage(LivingEntity target, DamageSource damageSource, float damage) {
        List<ActiveShield> shieldsInDrainOrder = activeShields(target).stream().sorted(ActiveShield.DRAIN_ORDER).toList();
        float remainingDamage = damage;
        Shield firstAbsorbingShield = null;
        boolean hudShieldAbsorbed = false;
        for (ActiveShield activeShield : shieldsInDrainOrder) {
            if (remainingDamage <= 0) {
                break;
            }
            if (!absorbsAndIsStillCurrent(target, activeShield, damageSource)) {
                continue;
            }
            Shield shield = activeShield.getShield();
            float absorbed = activeShield.absorbUpTo(remainingDamage);
            remainingDamage -= absorbed;
            if (firstAbsorbingShield == null) {
                firstAbsorbingShield = shield;
            }
            hudShieldAbsorbed |= shield.showsOnHud();
            runHook(shield, "onAbsorbed", () -> shield.onAbsorbed(target, activeShield, damageSource, absorbed));
            if (activeShield.isDepleted()) {
                end(target, activeShield, ShieldEndReason.BROKEN);
            }
        }
        if (hudShieldAbsorbed) {
            ShieldSync.sync(target);
        }
        if (firstAbsorbingShield != null) {
            showAbsorbParticles(target, firstAbsorbingShield);
        }
        return Math.max(0, remainingDamage);
    }

    @ApiStatus.Internal
    public static void endAllOnDeath(LivingEntity target) {
        for (ActiveShield activeShield : activeShields(target)) {
            end(target, activeShield, ShieldEndReason.TARGET_DIED);
        }
    }

    @ApiStatus.Internal
    public static void moveAllToReplacement(LivingEntity replacedEntity, LivingEntity replacement) {
        replacedEntity.getExistingData(AbilityAttachments.SHIELD_DATA).ifPresent(shieldData -> {
            replacement.setData(AbilityAttachments.SHIELD_DATA, shieldData);
            replacedEntity.removeData(AbilityAttachments.SHIELD_DATA);
        });
    }

    private static boolean absorbsAndIsStillCurrent(LivingEntity target, ActiveShield activeShield,
                                                    DamageSource damageSource) {
        return isCurrent(target, activeShield) && !activeShield.isDepleted()
                && canAbsorb(target, activeShield, damageSource) && isCurrent(target, activeShield);
    }

    private static boolean canAbsorb(LivingEntity target, ActiveShield activeShield, DamageSource damageSource) {
        try {
            return activeShield.getShield().canAbsorb(target, activeShield, damageSource);
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Shield {} threw in canAbsorb; not absorbing", activeShield.getShield().getId(),
                    exception);
            return false;
        }
    }

    private static void showAbsorbParticles(LivingEntity target, Shield shield) {
        if (target.level() instanceof ServerLevel serverLevel) {
            int colorRgb = shield.getColorRgb();
            Vector3f color = new Vector3f((colorRgb >> 16 & 0xFF) / 255.0f, (colorRgb >> 8 & 0xFF) / 255.0f,
                    (colorRgb & 0xFF) / 255.0f);
            double halfWidth = target.getBbWidth() / 2;
            serverLevel.sendParticles(new DustParticleOptions(color, ABSORB_PARTICLE_SCALE), target.getX(),
                    target.getY(0.5), target.getZ(), ABSORB_PARTICLE_COUNT, halfWidth, target.getBbHeight() / 4,
                    halfWidth, 0);
        }
    }

    private static boolean end(LivingEntity target, ActiveShield activeShield, ShieldEndReason reason) {
        Optional<ShieldData> shieldData = target.getExistingData(AbilityAttachments.SHIELD_DATA);
        if (shieldData.isEmpty() || !shieldData.get().removeIfCurrent(activeShield)) {
            return false;
        }
        if (shieldData.get().isEmpty()) {
            target.removeData(AbilityAttachments.SHIELD_DATA);
        }
        Shield shield = activeShield.getShield();
        ShieldSync.syncIfShownOnHud(target, shield);
        runHook(shield, "onEnded", () -> shield.onEnded(target, activeShield, reason));
        NeoForge.EVENT_BUS.post(new ShieldEndedEvent(target, activeShield, reason));
        return true;
    }

    private static void runHook(Shield shield, String hookName, Runnable hook) {
        try {
            hook.run();
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Shield {} threw in {}; skipping it", shield.getId(), hookName, exception);
        }
    }

    private static List<ActiveShield> activeShields(LivingEntity entity) {
        return entity.getExistingData(AbilityAttachments.SHIELD_DATA).map(ShieldData::snapshot).orElse(List.of());
    }

    private static boolean isCurrent(LivingEntity target, ActiveShield activeShield) {
        return target.getExistingData(AbilityAttachments.SHIELD_DATA)
                .map(shieldData -> shieldData.isCurrent(activeShield))
                .orElse(false);
    }

    @Nullable
    private static ActiveShield findActive(LivingEntity entity, Shield shield, @Nullable Entity applier) {
        UUID applierId = applier == null ? null : applier.getUUID();
        return entity.getExistingData(AbilityAttachments.SHIELD_DATA)
                .map(shieldData -> shieldData.get(shield, applierId))
                .orElse(null);
    }
}

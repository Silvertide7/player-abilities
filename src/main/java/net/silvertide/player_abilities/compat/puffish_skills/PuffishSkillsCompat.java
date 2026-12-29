package net.silvertide.player_abilities.compat.puffish_skills;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.puffish.skillsmod.api.Category;
import net.puffish.skillsmod.api.Skill;
import net.puffish.skillsmod.api.SkillsAPI;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.config.AbilityConfig;
import net.silvertide.player_abilities.config.AbilityConfigs;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class PuffishSkillsCompat {
    static final String SOURCE_PATH_PREFIX = "puffish_skills/";

    private record LeveledAbility(Ability ability, int level) {
    }

    private PuffishSkillsCompat() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(PuffishSkillsCompat::onDatapackSync);
        SkillsAPI.registerSkillUnlockEvent(PuffishSkillsCompat::onSkillChanged);
        SkillsAPI.registerSkillLockEvent(PuffishSkillsCompat::onSkillChanged);
    }

    private static void onSkillChanged(ServerPlayer player, ResourceLocation category, String skill) {
        AbilityAPI.markPlayerLimitsStale(player);
        SkillKey changedKey = new SkillKey(category, skill);
        for (Ability ability : AbilityRegistry.ABILITIES) {
            for (AbilityConfig.PuffishGrant grant : AbilityConfigs.puffishGrants(ability)) {
                if (new SkillKey(grant.category(), grant.skill()).equals(changedKey)) {
                    reconcile(player);
                    return;
                }
            }
        }
    }

    private static void onDatapackSync(OnDatapackSyncEvent event) {
        event.getRelevantPlayers().forEach(PuffishSkillsCompat::scheduleReconcile);
    }

    private static void scheduleReconcile(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        UUID playerId = player.getUUID();
        server.tell(new TickTask(server.getTickCount() + 1, () -> {
            ServerPlayer livePlayer = server.getPlayerList().getPlayer(playerId);
            if (livePlayer != null && !livePlayer.isRemoved()) {
                reconcile(livePlayer);
            }
        }));
    }

    private static void reconcile(ServerPlayer player) {
        if (SkillsAPI.streamCategories().findAny().isEmpty()) {
            PlayerAbilities.LOGGER.debug("Skipping Puffish reconcile for {}: Pufferfish's Skills has no categories loaded",
                    player.getGameProfile().getName());
            return;
        }
        Map<ResourceLocation, LeveledAbility> expectedBySource = new HashMap<>();
        Set<ResourceLocation> sourcesWithUnreadableSkill = new HashSet<>();
        AbilityRegistry.ABILITIES.forEach(ability -> {
            for (AbilityConfig.PuffishGrant grant : AbilityConfigs.puffishGrants(ability)) {
                ResourceLocation source = sourceFor(grant, ability);
                Optional<Boolean> unlocked = readUnlocked(player, new SkillKey(grant.category(), grant.skill()));
                if (unlocked.isEmpty()) {
                    sourcesWithUnreadableSkill.add(source);
                } else if (unlocked.get()) {
                    expectedBySource.merge(source,
                            new LeveledAbility(ability, grant.abilityLevel()),
                            (existing, incoming) -> incoming.level() > existing.level() ? incoming : existing);
                }
            }
        });
        List<String> revoked = new ArrayList<>();
        AbilityAPI.getGrantsBySource(player).forEach((source, abilityLevels) -> {
            if (!source.getNamespace().equals(PlayerAbilities.MOD_ID)
                    || !source.getPath().startsWith(SOURCE_PATH_PREFIX)
                    || sourcesWithUnreadableSkill.contains(source)) {
                return;
            }
            LeveledAbility expected = expectedBySource.get(source);
            for (Ability ability : abilityLevels.keySet()) {
                if (expected == null && AbilityAPI.revoke(player, source, ability)) {
                    revoked.add(ability.getId().toString());
                }
            }
        });
        List<String> desired = new ArrayList<>();
        List<String> granted = new ArrayList<>();
        expectedBySource.forEach((source, leveledAbility) -> {
            String abilityAtLevel = leveledAbility.ability().getId() + "@" + leveledAbility.level();
            desired.add(abilityAtLevel);
            if (AbilityAPI.grant(player, source, leveledAbility.ability(), leveledAbility.level())) {
                granted.add(abilityAtLevel);
            }
        });
        PlayerAbilities.LOGGER.debug("Puffish reconcile for {}: desired {}, granted {}, revoked {}, kept because unreadable {}",
                player.getGameProfile().getName(), desired, granted, revoked, sourcesWithUnreadableSkill);
    }

    private static Optional<Boolean> readUnlocked(ServerPlayer player, SkillKey skillKey) {
        try {
            Optional<Category> category = SkillsAPI.getCategory(skillKey.category());
            if (category.isEmpty()) {
                PlayerAbilities.LOGGER.warn("player_abilities puffish_grants references unknown Pufferfish category '{}'; revoking its grants",
                        skillKey.category());
                return Optional.of(false);
            }
            Optional<Skill> skill = category.get().getSkill(skillKey.skill());
            if (skill.isEmpty()) {
                PlayerAbilities.LOGGER.warn("player_abilities puffish_grants references unknown Pufferfish skill '{}' in category '{}'; revoking its grants",
                        skillKey.skill(), skillKey.category());
                return Optional.of(false);
            }
            return Optional.of(skill.get().getState(player) == Skill.State.UNLOCKED);
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.warn("Could not read Pufferfish skill '{}' in category '{}' for {}; keeping its grants",
                    skillKey.skill(), skillKey.category(), player.getGameProfile().getName(), exception);
            return Optional.empty();
        }
    }

    private static ResourceLocation sourceFor(AbilityConfig.PuffishGrant grant, Ability ability) {
        String sanitizedSkill = grant.skill().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_")
                + "-" + Integer.toHexString(grant.skill().hashCode());
        return PlayerAbilities.id(SOURCE_PATH_PREFIX + grant.category().getNamespace()
                + "/" + grant.category().getPath() + "/" + sanitizedSkill
                + "/" + ability.getId().getNamespace() + "/" + ability.getId().getPath());
    }
}

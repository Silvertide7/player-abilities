# Player Abilities

A personal NeoForge mod (Minecraft 1.21.1, NeoForge 21.1.230) that provides a framework / API for player abilities, both active and passive. Other mods (and this one) register abilities through the API; players acquire and use them in game.

## What we're building

### Active abilities

Castable abilities that behave like spells in Iron's Spells and Spellbooks:

- The player selects an ability from those they know, then casts it (instant, charged, or channeled casting is still to be worked out).
- Hotkey support so abilities can be selected/cast without opening a menu.
- Cooldowns, cast conditions, and resource costs are open design questions.

### Passive abilities

Always-on abilities that work like tags on the player: if the player has the passive, the effect is active. Example: a water-walking passive lets the player walk on water. No casting, no selection — possession is the ability. The exact data we need per passive (just an id, or id + config values) is still to be worked out.

### Triggered abilities

A third kind: `TriggeredAbility<T>` fires automatically on an `AbilityTrigger<T>` (e.g. drop below half health → heal), then goes on cooldown. `shouldTrigger(player, level, context)` filters; `onTrigger(player, level, context)` runs it and defaults to the old `onTrigger(player, level)`. `AbilityAPI.fireTrigger` passes the context; `AbilityAPI.trigger(player, ability)` passes null, `trigger(player, ability, context)` passes one.

### Ability charges

A gated ability can hold several uses that recharge one at a time. `GatedAbility.getMaxCharges(level)` (default 1), datapack `max_charges`.

- **Model**: the `Cooldown` record carries `availableCharges` and `maxCharges`. An entry exists while at least one charge is recharging. `isOnCooldown` means "no charges available", not "has an entry"; use `getCooldown(...).isPresent()` for the latter. One timer recharges one charge, then restarts until full.
- **Spending**: the engine's `spendCharge` replaces the old "start the cooldown" step. A running recharge is not restarted. Each spend and each level change re-reads max charges and the per-charge recharge time (`rechargeTicks`, which includes the cooldown attribute), so a lockout or an old level never sticks. Kill/damage requirements reset only when the last charge is spent.
- **API**: `setCooldown` locks out every charge (and `setCooldown(0)` refills); `reduceCooldown` shortens the charge recharging; `spendCharge` takes one charge without using the ability (false if not held or none available; true without spending in creative or with no recharge time, as for a use; requirement reset as for a use); `addCharges`, `getCharges`, `getMaxCharges`.
- **Config**: `AbilityConfig` was at the 16-field `RecordCodecBuilder` limit, so `cooldown_ticks` and `max_charges` live in the flattened `CooldownConfig` map codec. Group new keys the same way.
- **Compatibility**: one-charge abilities and saves from before charges behave exactly as before (`charges` and `max_charges` are optional in the saved cooldown).

- **Per-player numbers**: `adjustCooldownTicks`, `adjustMaxCharges`, `adjustEffectDurationTicks` (on `GatedAbility`), `adjustResourceMaxValue` and `adjustResourceHoldTicks` (on `Ability`) take the datapack-or-level value and return the player's. Resolve through the `ServerPlayer` overloads in `AbilityConfigs` (guarded and clamped); the cooldown attribute applies after. The player's max charges live in `AbilityData.resolvedMaxCharges` and sync as `Cooldown.full(max)` when nothing is recharging, so the client never recomputes them. `refreshChargeLimits` re-limits immediately on use, trigger, level change, login, respawn, grant, revoke and datapack reload. Everything else goes through the `AbilityData` stale flag, which `serverTick` (on `PlayerTickEvent.Post`) checks at most once per tick and clears after the refresh, so a mark made from inside an adjust hook is dropped rather than looping. `event/PlayerLimitInvalidationHandler` sets it at `PlayerTickEvent.Pre` when the player's `getAttributesToUpdate()` set is non-empty (vanilla clears it at the end of `LivingEntity.tick`, so enchantment modifiers re-applied every block are never seen), on `MobEffectEvent` Added / Remove / Expired, and on `LivingEquipmentChangeEvent` unless only durability or count changed; `AbilityAPI.markPlayerLimitsStale` is the public way for hooks reading other state. A reconcile every 100 ticks catches what these miss (a hidden effect level taking over, attribute changes made inside the player's tick by other mods). No mixin and no per-mob work, by design: this ships in a large modpack. Refreshes iterate the cached `getGrantedLevelsView` (invalidated on grant change and config generation) instead of copying the granted map. Game-test tick helpers must advance `tickCount`, or a FakePlayer's 0 runs the reconcile on every call. `getCharges` / `getMaxCharges` only read. A max change adds or removes that many charges from `Cooldown.chargeBalance`, which may go negative: charges spent before a drop are still owed and each needs its own recharge, so toggling an adjustment never refills. `availableCharges()` reads the balance clamped at 0; `addCharges` pays off debt first.
- **Per-player bar size**: `adjustResourceMaxValue(player, level, resolvedMaxValue)` returns the player's max, at least 1. On the server `getResourceMaxValue`, gains and costs given as a share of the bar run the hook fresh through `AbilityConfigs.resourceMaxValue`, which runs only this hook, so `adjustResourceHoldTicks` may read the max; a max hook must not read its own max (it gets the resolved value as its argument). The max drawn on the bar lives on the `AbilityResourceState`. In `serverTick`, with the charge refresh (stale flag or the 100-tick reconcile), `AbilityResources.holdersWhosePlayerMaxValueChanged` finds the bars whose max differs, the flag is cleared, and `resizeToPlayerMaxValue` stores and sends the new max, clamps the value (with `onResourceChanged`) and resolves resource attribute grants again. The flag is cleared between the two so a mark from an adjust hook is dropped but one from `onResourceChanged` is kept. A max change alone fires no `onResourceChanged`. Besides the charge invalidations, the flag is set on every effective level change, when a passive is switched on or off (toggle, adventure mode, structure), on every Pufferfish skill unlock or lock and on a Project MMO level up or down, so a node resizes the bar on the next tick; `AbilityAPI.markPlayerLimitsStale` (renamed from `markChargeLimitsStale` in 1.16.0; the old name is a deprecated alias marked for removal) covers anything else. A shrink caused by the hook only happens in this resize, which runs after the tick has put gear modifiers back; until then a gain leaves a value above the fresh max alone. The ability's own level change and a datapack reload still clamp at once. Attribute grants read the max on the state, so they always match the bar. The client never runs the hook: it reads the last synced max while it has a state for the bar and the unadjusted config max otherwise. A resource at 0 has no state on the server, so an empty bar already on screen keeps its size until the next `showOnHud`.

Dev abilities `dash` (3 charges), `lucky_dash` (every hook, keyed on the Luck attribute) and `reserve` (5 pips kept through logout, 10 while the passive `reserve_expansion` is held and on, 1 armor toughness while full), with `DevChargeGameTests` and `DevPlayerAdjustGameTests`, live in the dev package; the bar resize tests are in `DevKeptResourceGameTests`. In a dev client grant and revoke `reserve_expansion` to watch the bar resize.

### Kept resources

An ability resource can outlive logout and death. `AbilityResource.persistence` (datapack `resource.persistence`) is `NONE` (default: lost on logout and death), `LOGOUT` (kept through logout, lost on death) or `LOGOUT_AND_DEATH`. `AbilityResource.keptWithoutDecay(max, colors, persistence)` is the usual way to declare one.

- **Saving**: `AbilityData.CODEC` writes `kept_resources` (ability id → value and level) for states whose config persistence survives logout. Persistence is always read from config (`AbilityConfigs.resourcePersistence(ability, level)`), never cached on the state. Only the value and level are saved; hold and decay progress restart on load. The field is lenient, so a damaged entry costs the kept values and not the player's grants.
- **Loading**: a loaded state has no max, colours or attribute modifiers until `AbilityResources.restoreKeptAfterLoad` runs (login and respawn, after passives are reapplied and before `syncAllState`, which sends it). It re-reads the config, restarts the hold, reapplies resource attribute grants, drops anything the config no longer keeps (with `onResourceChanged(…, value, 0)`), and fires `onResourceChanged(player, level, 0, value)` so abilities rebuild whatever they derive from the value. The saved value is not clamped here: gear and other mods' attribute modifiers are not back yet at login and respawn, so a max value hook reading them would report too little and the value would be lost for good. The state's max is raised to the saved value if it is smaller, the stale flag is set, and the resize on the first tick clamps against the real max, with a second `onResourceChanged`. For that one tick the value can be above `getResourceMaxValue` and a grant with a full-bar threshold applies.
- **Death and replacement**: `onDeath` clears what does not survive death. `onClone` runs after NeoForge has copied the attachment through the codec; `clearAllLostWhenPlayerIsReplaced` removes from the copy what the new player should not have (on death, anything not surviving death, including points gained after the death clear), then clears the same on the original, so the hooks see the new player already without it. Kept resources get no `onResourceChanged(…, 0)`.
- **Passive switched off**: a kept resource stays, and can still be added to and spent, while its passive is off (toggle or exclusive-group switch). `AbilityResources.holderLevel` ignores the off switch for kept resources; `activeLevel` (the reader's level for resource attribute grants) does not, so the passive's own grants from the resource stop while it is off and return when it is switched back on. A resource that is not kept is still cleared.
- **Still lost**: revoking the ability from its last source, or disabling it by config, clears the resource whatever its persistence.
- **HUD**: a kept resource hides after `kept_resource_idle_seconds_before_hiding` (client config, default 10, 0 never hides) without a sync packet for it. Every value change sends one, as does a gain attempt while full, the start of a charged or channelled cast that costs it, a cast refused for not having enough, a cost that requires but consumes nothing, a creative-mode cast, and `AbilityAPI.showResourceOnHud`; all of these go through `showOnHud`, which sends nothing for a resource that is not kept. The client decides "kept" from the synced config, so the packet is unchanged. A hidden bar keeps its state and takes no slot in the stack. Bars also show for the idle time after login, respawn, dimension change and datapack reload. A kept resource at 0 has no state on the server, so `showOnHud` sends `SyncResourcePayload.shownEmpty` (value 0 with a max; a clear has max 0) and the client draws an empty bar until it has been idle, or for 10 seconds when idle hiding is off. Spending down to 0 still fades the bar at once.

Dev resources `spoils` (1000, kept through death) and `bounty` (10 pips, kept through logout, 1 armor toughness while it holds any) and `DevKeptResourceGameTests` live in the dev package; fill them with `/playerabilities resource set`.

### Resource bar segments

`AbilityAPI.setResourceBarSegments(player, ability, List<ResourceBarSegment>)` draws the filled part of a resource bar in several colours. It only changes drawing: the ability keeps its own record of what filled the resource and tells the bar how to split it.

- **Weights, not lengths**: a `ResourceBarSegment(colorArgb, amount)` is a share of the fill, in list order. The fill length still comes from the resource value, so stale segments can never show the wrong amount, only the wrong proportions. An empty list returns to the normal colour; `fillAtMaxArgb` is ignored while segments are set. Pips take the colour of the segment their centre falls in.
- **Lifetime**: segments live on the `AbilityResourceState`, are not saved, and go with the state when the value reaches 0. The call returns false for a resource at 0, so add the value first. After login and respawn a kept resource has none; re-send them from `onResourceChanged`, which the restore fires with `0 → value`.
- **Keeping them right**: `onResourceChanged` fires for every value change (costs, decay, clamps, commands), so that is where an ability adjusts its record and sets the segments again.
- **Sync**: they ride on `SyncResourcePayload` (hand-written codec, because it has more fields than `composite` takes). An unchanged list sends nothing; a changed one sends the resource packet, which also shows a hidden kept bar. Amounts of 0 or less are dropped and the list is cut at `MOST_SEGMENTS_PER_BAR` (16).

`DevSpoilsColors` fills dev `spoils` 100 at a time in gold, green or blue with a gold nugget, emerald or diamond; the tests are in `DevKeptResourceGameTests`.

### Use movement and cast conditions

Rules for charged and channelled uses on `ActiveAbility`, all checked in `AbilityAPI.beginUse` / `tickActiveUse`.

- **Movement**: `getUseMovement(level)` returns `UseMovement.NORMAL`, `slowed(0..1)` or `FROZEN` (speed and jump strength to 0). `attribute/UseMovementModifiers` adds transient `ADD_MULTIPLIED_TOTAL` modifiers with the one id `player_abilities:use_movement` when the use starts. `completeUse` removes them before `onUseComplete`, so every ending clears them even if a hook throws; login and `PlayerEvent.Clone` (on the replacement player) also clear them. `event/UseMovementHandler` zeroes the motion of any jump while the jump modifier is present (both sides; the attribute syncs), so Jump Boost and the sprint-jump push cannot get round the freeze. Air steering, swimming, flight and elytra do not read movement speed, so a freeze does not stop them; pair it with `requiresOnGround` or `requiresStationary`.
- **Stationary**: `requiresStationary()` with `getUseDriftAllowanceBlocks(level)` (default `DEFAULT_USE_DRIFT_ALLOWANCE_BLOCKS`, 0.5), measured on x and z only.
- **Grounded**: `requiresOnGround()` refuses the cast unless `player.onGround()`, and cancels a use in progress when the player leaves the ground.
- **Interrupting damage**: `PlayerLifecycleHandler.onPlayerDamagedDuringUse` (`LivingDamageEvent.Post`, which fires for every hit that is not refused outright, including blocked hits and hits inside invulnerability frames) calls `AbilityAPI.recordDamageDuringUse`, which flags the `ActiveUse` unless the damage is in the tag `player_abilities:does_not_interrupt_use` (`AbilityAPI.DAMAGE_THAT_NEVER_INTERRUPTS_A_USE`). `tickActiveUse` cancels a flagged use if the ability `isInterruptedByDamage`, so hooks never run inside the damage event. Do not go back to polling `hurtTime`: vanilla leaves it alone for hits inside invulnerability frames, so tagged damage would hide real hits. The tag holds only an optional reference to `#irons_spellbooks:long_cast_ignore`, so it is empty without Iron's Spells. That is deliberate: the mod ships no exemptions of its own, and packs and ability mods add what they want. Game tests post the event by hand because FakePlayers cannot be hurt.
- **Animation**: `getUseAnimation(level)` (datapack `use_animation`) names a Player Animator animation, e.g. `irons_spellbooks:long_cast`. `SyncAnimationPayload` goes to the user and everyone tracking them when the use starts and ends, and to a player who starts tracking mid-use (who sees it from its first frame). The id that was started is kept on the `ActiveUse`, so the stop is sent even if a datapack reload removes the animation mid-use. `compat/player_animator/PlayerAnimatorCompat` plays it on its own layer, added to a player the first time they animate, with first-person arms and items shown as Iron's does by default; without Player Animator the packet is ignored. An unknown id logs one warning per id. It does not copy Iron's arm-follows-aim adjustment or off-hand mirroring.
- **Animations outside a use**: `AbilityAPI.playAnimation(player, animationId)` and `stopAnimation(player)` use the same packet and layer, for instant abilities and finish animations. A player shows one ability animation at a time. Played during a use (from `onUseTick`), it replaces the use's animation and is stopped when the use ends. Played while the use is completing (from `onUseComplete` or `onUseReleased`), it takes over: the use sends no stop, so the two crossfade and a finish animation plays out. `onUseStart` runs before the use exists, so declare the charge animation with `getUseAnimation`. Outside a use nothing stops a looping animation but `stopAnimation` or the player being replaced.
- **Config**: `use_ticks`, `use_movement` (`"normal"`, `"frozen"` or a number), `use_drift_blocks`, `use_animation` (an id or one per level) and `can_be_countered` share the flattened `UseConfig` map codec; all five warn on abilities that are not charged or channelled.

Dev abilities `frozen_focus`, `wide_focus` and `grounded_focus` (`UseRuleTestAbility`), `restful_meditation` slowed to 0.3, and `DevUseRuleGameTests` live in the dev package.

### Marks

Status effects that abilities place on any living entity (hunter's mark, marked for death), separate from abilities themselves. Several marks coexist on one target. Everything goes through `api/mark/MarkAPI`; a mark type subclasses `api/mark/Mark` and is registered in the `player_abilities:marks` registry (`MarkRegistry.MARKS`).

- **Identity**: an instance is keyed by (mark, applier). `MarkScope.PER_APPLIER` (default) gives each applier their own instance; `SHARED` gives one per target.
- **Applying**: `apply` creates at 1 stack or refreshes — it never shortens, weakens, or changes stacks. `applyStacks` adds stacks and refreshes. `addStacks` / `setStacks` only change an existing instance and do not refresh. Duration `MarkAPI.INFINITE_DURATION` (-1) never expires.
- **Stacks**: `getMaxStacks`, optional consume when a stack gain hits the cap (`isConsumedAtMaxStacks`), optional decay (`getStackDecayIntervalTicks`: the duration is a hold, then one stack is lost per interval).
- **Target limit**: `getMaxTargetsPerApplier` ends the applier's oldest target with `REMOVED`. Only enforced for `PER_APPLIER` marks that have an applier.
- **Hooks on `Mark`**: `onApplied`, `onTick`, `onStacksChanged`, `modifyIncomingDamage`, `onDamageTaken`, `onDeath`, `onEnded(reason)`. End reasons: `EXPIRED`, `REMOVED`, `TARGET_DIED`, `CONSUMED`. Hooks may call back into `MarkAPI`, so engine code must re-read state after invoking one.
- **Events**: `MarkApplyEvent` (cancellable; carries `isRefresh`, duration and level with setters, re-validated after posting), `MarkEndedEvent`. A refresh still never shortens or weakens, so a listener lowering the duration or level of a refresh has no effect; levels are only clamped from below.
- **Storage**: the `mark_data` attachment is deliberately not serialized — marks are lost on logout, unload, and restart, and dropped silently (no `onEnded`) when the target leaves the level. Per-instance state is a plain `Object` via `MarkInstance.getData` / `setData`.
- **Sync**: `network/MarkSync` sends a mark to its applier, and to every watcher only if its outline or particle visibility is `EVERYONE`.
- **Visuals**: `client/MarkVisuals` (particles, stack pips when `showsStacks`) plus two client mixins in `mixin/` for the per-viewer coloured outline. The outline, particles, and pips all use `getColorRgb`; `getPriority` picks the outline when several marks are visible.

Dev marks (`HuntersMark`, `MarkedForDeathMark`, `ExposedMark`) and `DevMarkGameTests` live in the dev package; run the tests with `./gradlew runGameTestServer`.

### Auras

An area effect centred on a player (the owner) that affects living entities within a radius. Separate from abilities and marks; anything can start one (a passive's `onActivated`, a triggered or active ability, a mark's `onEnded`). Everything goes through `api/aura/AuraAPI`; an aura type subclasses `api/aura/Aura` and is registered in the `player_abilities:auras` registry (`AuraRegistry.AURAS`).

- **Identity**: one instance per aura type per owner. Owners are `ServerPlayer`s only.
- **Keeping one on**: use `INFINITE_DURATION` and `stop`. Calling `start` every tick with a short duration works but sends the owner a packet each time to keep the HUD timer right.
- **Starting**: `start` creates or refreshes; a refresh never shortens the duration or lowers the level. Duration `AuraAPI.INFINITE_DURATION` (-1) runs until stopped.
- **Targets**: `AuraTargets` is `ALL`, `HOSTILE` (vanilla `Enemy`), `NON_HOSTILE`, `ALLIES` (same scoreboard team, or owned by the owner) or `NON_ALLIES`. `affectsOwner` includes the owner regardless of the filter. `canAffect` is a final per-entity override.
- **Pulses**: the engine scans every `getPulseIntervalTicks` (default 20), with one world query per owner per tick shared by every aura due that tick. The first pulse is on the owner's next tick after `start`. Nothing ticks on affected entities.
- **Delivery**: `getEffectGrants` lists vanilla effects re-applied each pulse as ambient effects, lasting at least until just after the next pulse so they wear off on their own. For anything else use the hooks, e.g. apply a mark in `onEntityEntered` and remove it in `onEntityLeft`. Do not add attribute modifiers to affected entities directly; they are saved with the entity and would outlive the aura.
- **Hooks on `Aura`**: `onStarted`, `onEntityEntered`, `onEntityLeft`, `onPulse`, `onEnded(reason)`. Every entity that entered gets `onEntityLeft` exactly once, including when the aura ends. End reasons: `EXPIRED`, `STOPPED`, `OWNER_DIED`, `OWNER_LOGGED_OUT`, `OWNER_RESPAWNED` (the player object was replaced without a death, e.g. returning from the End). Hooks may call back into `AuraAPI`, so engine code must re-check `isCurrent` after invoking one. A hook that throws is logged and skipped, the same as ability hooks.
- **Events**: `AuraStartEvent` (cancellable; carries `isRefresh`, duration and level with setters, re-validated after posting), `AuraEndedEvent`.
- **Storage**: the `aura_data` attachment is not serialized. Auras end on death, logout and any other player replacement; passives are re-activated on login and respawn, which restarts theirs.
- **Sync**: `network/AuraSync` sends only on start, end, level change and duration extension, to the owner when the aura shows on their HUD or its ring is visible to them, and to tracking players only when `getRingVisibility` is `EVERYONE`. The client holds only auras it should draw.
- **HUD**: each of the owner's auras is listed in `AbilityHudOverlay` under the ability effect timers: a swatch in `getColorRgb`, the name from the `aura.<namespace>.<path>` translation key, and a countdown when timed. `showsOnHud` (default true) opts one out. Because of this the owner's client is told about an aura when it shows on the HUD or its ring is visible to them, and is resynced when a refresh extends the duration.
- **Visuals**: `client/AuraVisuals` draws a low translucent ribbon at the radius in `getColorRgb`, fading out towards the top, with `client/AuraRingRenderType` (translucent quads that do not write depth, so the ring never cuts holes in rain or itself). It is deliberately faint; terrain hides it.

Dev auras (`RallyingAura`, `DreadAura`) and `DevAuraGameTests` live in the dev package; in a dev client right-click glowstone dust to toggle Rallying and redstone to start Dread.

### Absorb shields

A damage-absorbing pool an ability places on any living entity, separate from vanilla absorption hearts. Everything goes through `api/shield/ShieldAPI`; a shield type subclasses `api/shield/Shield` and is registered in the `player_abilities:shields` registry (`ShieldRegistry.SHIELDS`).

- **Identity**: keyed by (shield, applier) like marks, using `MarkScope` (`PER_APPLIER` default, `SHARED`).
- **Applying**: `apply(target, shield, applier, amount, durationTicks, level)` creates or refreshes. A refresh never weakens: the amount and max amount take the larger value, and the duration only extends. `ShieldAPI.INFINITE_DURATION` (-1) never expires.
- **Absorbing**: `event/ShieldEventHandler` hooks `LivingDamageEvent.Pre` at `LOW`, after armor, enchantments, Resistance and `Pre` listeners at `NORMAL` or above, and before vanilla absorption hearts. The lethal-damage trigger (`PlayerLifecycleHandler.onLethalDamage`) must stay at `LOWEST`, below shields, so a hit a shield soaks never counts as lethal. Do not move shields to the `ABSORPTION` reduction stage: vanilla subtracts whatever that stage reports from the absorption hearts too. Several shields drain highest `getPriority` first, then soonest to expire. `canAbsorb` filters by damage; the default skips `#minecraft:bypasses_invulnerability` (`/kill`, void). Amounts must be finite and positive.
- **Hooks on `Shield`**: `onApplied`, `onAbsorbed` (also called for the hit that breaks it), `onEnded(reason)`. End reasons: `BROKEN`, `EXPIRED`, `REMOVED`, `TARGET_DIED`. Hooks and `canAbsorb` are guarded like aura hooks; engine code re-checks `isCurrent` after each.
- **Events**: `ShieldApplyEvent` (cancellable; carries `isRefresh`, amount, duration and level with setters, re-validated after posting), `ShieldEndedEvent`.
- **Storage**: the `shield_data` attachment is not serialized, so NeoForge never copies it. Shields end on death and are dropped silently (no `onEnded`) when an entity unloads or a player logs out. `moveAllToReplacement` carries them to the new entity when a player is replaced without dying (End return) and on mob conversion (`LivingConversionEvent.Post`); the player is resynced on respawn and dimension change.
- **Sync and visuals**: `network/ShieldSync` sends a player only their own shields that `showsOnHud`. The HUD status list shows each with a vertical gauge in `getColorRgb`, the `shield.<namespace>.<path>` name, the amount left and a timer. Absorbing sends dust particles in the shield's colour from the server, so mobs need no client state.

Dev shields (`DevShields`: Ward, Fire Ward, Bulwark, Throwing) and `DevShieldGameTests` live in the dev package; in a dev client right-click lapis for Ward and magma cream for Fire Ward, on yourself or on a mob.

### Selections

A highlight a player sees on an entity, a block or a spot on the ground, plus the raycasts that pick one. Everything goes through `api/selection/SelectionAPI`. There is no registry and no type to subclass: a selection is a key, a target and a colour.

- **Finding**: `findEntity(player, range, filter)`, `findLivingEntity`, `findBlock` and `findGround` raycast from the player's eyes. Entities behind a collidable block are not found, nor are the player's own mount and passengers, entities invisible to the player, or anything not `isPickable` (items, XP orbs, most projectiles). There is no aim assist. `findBlock` uses outline shapes (what the crosshair shows); `findGround` uses collision shapes, so it passes through grass. `findGround` on a wall drops to the floor below the hit, up to 8 blocks.
- **Identity**: one selection per `ResourceLocation` key per player, normally the ability id. Selecting again under the same key replaces it, whatever its kind.
- **Selecting**: `selectEntity`, `selectBlock`, `selectGround(…, radiusBlocks, …)` take a colour and a duration, and `selectEntity` has an overload taking `circleRadiusBlocks` (without it the circle fits the hitbox) (`INFINITE_DURATION` is -1). Reselecting the same target only moves the expiry and sends nothing, so an ability can call it every tick while aiming.
- **Opacity**: each select method has an overload taking an opacity from 0 to 1 (anything else, or NaN, is refused). For entities and ground it is the circle's fill and the base of its fading wall (default `DEFAULT_CIRCLE_OPACITY`, 0.22; the wall base is drawn a little stronger than the fill, as before); for blocks it is the line box (default `DEFAULT_BLOCK_OUTLINE_OPACITY`, 1), which writes no depth so a faint box never cuts holes in rain. The entity glow outline is always solid: vanilla's outline buffer has no partial alpha. Calling the entity overloads with an int literal radius and no opacity is ambiguous; write the radius as a float.
- **Reading**: `getSelectedEntity` / `getSelectedBlock` / `getSelectedGround`, `hasSelection`, `clear`, `clearAll`.
- **Ending**: on expiry, and for entities when the target dies, unloads or is in another level. All of a player's selections end on respawn and dimension change: the server attachment is not copied to a replacement player and is cleared on dimension change, and the client drops its list on `ClientPlayerNetworkEvent.Clone`. No hooks or events.
- **Storage**: the `selection_data` attachment is not serialized. Expiry is an absolute game time, so nothing counts down per tick.
- **Sync and visuals**: only the selecting player is told (`SyncSelectionsPayload`, the whole list without keys on each change). `client/SelectionVisuals` keeps the list in a static, cleared on logout. Entities get the glow outline through the two outline mixins, which ask `client/EntityOutlineColors` (a selection colour wins over a mark colour), and a circle at their feet; ground gets the same circle at the given radius; blocks get a line box around the bounding box of their shape (stairs get a full cube). The circle reuses `AuraVisuals.drawRing` and `AuraRingRenderType`. The line box uses `SelectionOutlineRenderType` rather than `RenderType.lines()`, whose output state would rebind the main render target during the particles stage in Fabulous graphics; circles are flushed before the lines.

Dev items (`DevSelections`) and `DevSelectionGameTests` live in the dev package; in a dev client right-click an amethyst shard to select the entity you look at (sneak for a 3-block circle), flint for a block and a feather for the ground (sneak for a stronger fill; looking at nothing clears it).

### Exclusive groups

Abilities that share an exclusive group (`Ability.getExclusiveGroup`, datapack `exclusive_group`) are never on together. `AbilityAPI.activatePassive` and `activateEffect` call `turnOffRestOfExclusiveGroup`, which ends the other members' effects (`removeEffect`) and toggles off the other held passives (`setPassiveEnabled(false)`). Abilities in a group should start whatever they keep running, such as an aura, in `onActivated` / `onEffectStart` and stop it in `onDeactivated` / `onEffectEnd`; the aura engine knows nothing about groups. `category`, `exclusive_group` and `player_toggleable` share the flattened `CategoryAndSwitchingConfig` map codec because `AbilityConfig` is at the 16-field limit.

A passive with `isPlayerToggleable` false (datapack `player_toggleable`) can only be switched by code: `handleTogglePassive` drops the toggle packet and the Ability Book shows its state without a clickable switch. With an exclusive group this makes a stance; a `TriggeredAbility` whose `onTrigger` calls `setPassiveEnabled(player, stance, true)` switches into it. A locked passive gets its toggle reset by `applyStartingState` on first grant and when config re-enables it: off if another member of its group is on (a held, enabled passive or a running effect), otherwise on. The first stance granted is the starting one, and an old off flag never survives a revoke and regrant.

Dev stances (`iron_stance`, `swift_stance`, the hand-locked `berserk_stance`, the `war_cry` active, and the `berserk_at_half_health` / `iron_on_kill` triggered switches) and `DevExclusiveGroupGameTests` live in the dev package.

### Disabled in adventure mode

An ability with `isDisabledInAdventureMode()` (datapack `disabled_in_adventure_mode`, in `CategoryAndSwitchingConfig`) stays held but is switched off while the player is in adventure mode. Its level is not dropped to 0, because that is a revoke and would wipe cooldowns, the selection and kept resources.

- **State**: `AbilityData.abilitiesOffHere` (not saved) is the set currently applied: `AbilityConfigs.disabledInAdventureMode()` in adventure mode, `disabledInProtectedStructures()` inside a protected structure, both when both apply, otherwise empty. `serverTick` and `beginUse` compare it with the player's real game mode and the structure flag and switch the difference one ability at a time, marking each just before it is switched, so a hook that toggles or revokes another passive still sees its real state. Because a cast can now start the switch, a hook that casts during a switch re-enters it; each loop skips an ability already in the state it is heading for, so hooks fire once. This also covers datapack reloads and mods that skip the game mode event. Login and respawn load it before passives are reapplied. `SyncAbilitiesPayload` carries the held part to clients.
- **Which check to use**: `isSwitchedOff(ability)` is "off for any reason" (this, or a passive toggled off) and is what decides whether something runs; `isPassiveEnabled` and `getPassiveLevel` read it. `isPassiveDisabled` is only the player's saved toggle, which switching for the game mode never changes. `getLevel` and `isGranted` still report the ability as held, so other mods should ask `AbilityAPI.isSwitchedOff(player, ability)` (works on the client) before acting on an active or triggered ability.
- **Protected structures**: with the optional Structure Shield mod (1.2.0 or newer), a player in survival or adventure mode inside one of its protected structures has abilities switched off the same way; creative and spectator are exempt. It has its own flag, `Ability.isDisabledInProtectedStructures()` (datapack `disabled_in_protected_structures`, default false, in `CategoryAndSwitchingConfig`); the adventure mode flag does not cover structures. `AbilityConfigs` caches the two flagged sets and their union, and `abilitiesToSwitchOff` picks one without allocating. While no ability is flagged, Structure Shield is never asked. `compat/structure_shield/StructureShieldCompat` asks it into `AbilityData.isRestrictedByAStructure`: every 10 ticks in `serverTick`, every tick while a use is in progress (so a use started at the door is cancelled on the first tick inside), and on every cast in `beginUse`, which also switches at once. Passives and triggers can lag up to 9 ticks behind a boundary. "Inside" is a structure piece's bounding box, so a village or a mineshaft is entered and left repeatedly, switching each time. A chunk that is not fully loaded counts as unprotected, including at login. A cast refused inside shows `disabled_in_protected_structure`; the adventure mode message wins when the ability is also off for adventure mode. The Ability Book shows a line per flag, the structure one only when Structure Shield is installed. A movement ability can call `AbilityAPI.isKeptOutByAStructureAt(player, ability, pos)` to refuse an endpoint inside; nothing in this mod calls it. `DevProtectedStructureGameTests` covers it, with the hook-counting, structure-only `counting_hide_a` / `counting_hide_b`; `survival_focus` carries both flags.
- **Exclusive groups**: a passive granted while it is off here starts toggled off if another member of its group is on, so at most one comes back on.
- **While off**: casts are refused with a message and a use in progress is cancelled; triggers do not fire; effects end and `activateEffect` does nothing; passives are deactivated; resources behave as for a passive that is off. Cooldowns and requirements keep progressing. `setPassiveEnabled(true)` returns false.
- **Not stopped**: vanilla effects, auras, marks, shields and `AbilityTickJobs` an active or triggered ability already started, unless it ends them itself in `onEffectEnd`.

Dev abilities `survival_hide`, `everyday_hide`, `survival_focus`, `survival_reflex`, the `linked_*` passives (hooks that switch each other) and `DevAdventureModeGameTests` live in the dev package.

### Mana costs and Iron's Spells cast rules

With the optional Iron's Spells 'n Spellbooks mod (4.0.0 or newer, which requires Skillcasting, a separate mod that now does the casting), a gated ability can cost mana as well as, or instead of, a resource cost. `GatedAbility.getManaCost(level)` (default 0), datapack `mana_cost` (a number or one per level).

- **Checking and paying**: mana follows the resource cost exactly. `beginUse` refuses the cast with "Not enough mana" before any hook runs; a charged or channelled use checks again in `completeUse` and is cancelled if mana ran out; a trigger does not fire. Every check comes before any payment, so a cast short on either cost spends neither. `payDeclaredCosts` pays the resource cost and then the mana. Creative players are never checked or charged.
- **Compat**: `compat/irons_spellbooks/IronsSpellbooksCompat` (`hasMana`, `spendMana`) is the only code that touches Iron's classes, inside a nested class that loads only when the mod is present. Without the mod `hasMana` is true and `spendMana` does nothing, so a mana cost is ignored and the Ability Book hides the "Costs N mana" line. Spending goes through `MagicData.addMana` with `ManaChangeSource.OTHER`, which fires Iron's `ChangeManaEvent` and never takes mana below 0 (`setMana` does neither), then `SyncManaPacket.syncFor`.
- **Config**: `resource_cost` and `mana_cost` share the flattened `CostConfig` map codec because `AbilityConfig` is at the 16-field limit.
- **Engine and compat**: the engine calls the compat class only for costs (`hasMana`, `spendMana`), because no event exists at the completion re-check. Every other rule is a listener registered by `IronsSpellbooksCompat.init`, as in `PmmoCompat`.
- **One cast at a time**: an `AbilityPerformEvent` listener cancels any active ability while Skillcasting's `SkillcastingData.isCasting()`, and a `SkillCastEvent.PreCast` listener cancels a spell while the player has a use in progress. Dispensers and other casters with no entity fire that event too, so it checks `caster().get()`; `entityOwner()` would also match a spell cast elsewhere on the player's behalf. Triggered abilities are not affected. Both show an action bar message. A use that is already completing does not count, so an ability may cast a spell from `onUseReleased`.
- **Counterspell**: on Iron's `CounterSpellEvent.Pre` (listened to at `LOWEST`, so a mod that cancels the counter wins; `Post` only fires when Counterspell itself stopped a spell, recast or magic effect, so it misses a player who is only using an ability) a targeted player's use is cancelled and one charge is spent with `spendCharge`, as Iron's puts a countered spell on cooldown. Costs are not paid, but `spendCharge` resets kill and damage requirement progress as a use does. The event is left uncancelled so the rest of Counterspell still runs; if it finds nothing of its own to stop on that player, it passes through and can counter whoever is behind them. An ability with `ActiveAbility.canBeCountered()` false (datapack `can_be_countered`, default true) is left alone, for wind-ups that are not magic; dev `restful_meditation` opts out.
- **Without the mod**: a `mana_cost` in a datapack logs a warning on load and is ignored.
- **New config keys** must also be added to `AbilityConfigs.KNOWN_CONFIG_KEYS`, or a datapack using them logs "unknown key (typo?)" while still working. Codec-only tests do not catch this; the dev datapack files for `soul_echo`, `warded_focus` and `twin_focus` do, in the game test log.
- **Optional spending**: there is no optional cost in the engine. An ability that is stronger when it spends a resource it does not require asks `AbilityAPI.meetsResourceCost` and calls `payResourceCost` itself in `onUse` or `onUseReleased`.

Dev resource `soul_shards` (5), `soul_mend` (20 mana, spends 3 shards if held to heal more), the charged `soul_burst` (30 mana and 2 shards, animated with `irons_spellbooks:charge_raised_hand` and `long_cast_finish` on release; `soul_mend` plays `instant_self`), the datapack-configured `soul_echo` (triggered, 15 mana), `warded_focus` (animated, not counterable) and `twin_focus` (two charges), `DevManaCostGameTests` and `DevSpellCastGameTests` live in the dev package; set mana with Iron's `/mana` command.

### HUD status icons

The HUD corner lists, above the selected-ability widget: active ability effects, ability indicators, the player's auras, and their absorb shields. Each is a small icon with an optional label.

- **Indicators**: `AbilityAPI.showIndicator` / `hideIndicator` / `isIndicatorShown` let any ability show its icon while it is doing something (e.g. a passive that only works in the dark). The set lives in `AbilityData`, is not serialized, and syncs only when it changes, so calling show or hide every tick is free. Hidden automatically when the ability is revoked or a passive is deactivated, and `showIndicator` does nothing for an ability the player does not hold or a passive they have turned off.
- **Client config**: `hud_status_display` is `ALWAYS` (default: icons stay while `CONTEXTUAL` / `MINIMIZE` hide the widget, dropping into its corner and sliding back up when it returns), `WITH_HUD`, or `OFF`. `NEVER` on `hud_display` hides them regardless. `hud_status_labels` turns the text beside the icons off.

### HUD messages

`AbilityAPI.showMessage(player, Component[, colorRgb[, durationTicks]])` shows a short temporary line on the HUD. The colour (default white) applies wherever the component has none of its own; the duration (default 60 ticks) is clamped to 1–200 and does not count the fade-out. Nothing is stored on the server; it is one `ShowMessagePayload`. `client/HudMessageStack` holds up to 6; beyond that it drops the one fading or due to fade, otherwise the oldest. One message fades at a time, the oldest whose time is up, so a short message can leave from above a longer one. Its row collapses as it fades, clipped at the edge nearest the corner, so it sinks behind the row before it and the rest slide towards the corner. Text is not wrapped, so messages should be short. The client config `hud_message_background` (default true) turns off the dark backing. `AbilityHudOverlay.renderMessages` draws them past the last status line, in the `hud_position` corner, inside the status scissor so they never cover the widget while the status lines slide. In a bottom corner they never sit lower than 4 pixels above the hotbar, health, armor, food and air bars (`Gui.leftHeight` / `rightHeight`, whichever is taller), even when no ability HUD is showing. Like ready notices they still show when `hud_display` is `NEVER`. `HudMessageStack` must stay free of client-only imports, because `DevMessageGameTests` runs it on the game test server. In a dev client right-click paper for one message, sneaking for three.

### Level changes and the public surface

- **Level changes**: `Ability.onLevelChanged(player, oldLevel, newLevel)` and `AbilityLevelChangedEvent` fire whenever the effective level changes: grant, revoke, another source raising or lowering it, and datapack reload (newly disabled → 0, newly enabled → level, `max_level` changed). Granted is 0 → N, revoked is N → 0. Reload handling is all in `AbilityAPI.applyReloadedConfig`, fed by `AbilityConfigs` with the pre-reload max level of every ability whose cap changed. It reclamps resources and refreshes charge limits before announcing, and cancels a use in progress whose level changed, like a grant does. Only live changes are announced: a level that differs at login because the datapack changed while the player was offline fires nothing. A hook that grants or revokes inside `onLevelChanged` gets nested events, like the other hooks.
- **Internal methods**: engine entry points on the `*API` classes (`serverTick`, `recordKill`, `activatePassive`, `absorbDamage`, `moveAllToReplacement`…) and the `Cooldown` mutators are `@ApiStatus.Internal`. They stay public because event handlers and dev tests in other packages call them; truly hiding them would mean moving every handler into the API packages.
- **Colours**: resource colours are ARGB and their constructors refuse alpha 0; marks, auras, shields and selections take RGB.

### Registration

A registry so abilities can be declared and looked up by id — both built-in abilities and abilities added by other mods through the API. How players are *granted* abilities (commands, data attachments, compat mods below) is part of the design.

### Mod compat

- **Project MMO**: gate ability *use* behind a skill level (e.g. can't cast until Magic 20).
- **Pufferfish's Skills**: both gate and *grant* abilities (active or passive) via skill tree nodes — unlocking a node gives the player the ability.
- **Iron's Spells and Spellbooks**: abilities can cost mana from Iron's mana pool and share its one-cast-at-a-time, counterspell and damage rules (see Mana costs and Iron's Spells cast rules).

- **Structure Shield**: abilities flagged `disabled_in_protected_structures` are off inside its protected structures (see Disabled in adventure mode).

Compat must be optional: the mod works standalone when none of them is installed.

## Project info

- Mod id: `player_abilities`
- Base package / group: `net.silvertide.player_abilities`
- Main mod class: `src/main/java/net/silvertide/player_abilities/PlayerAbilities.java`
- Mod metadata: `src/main/templates/META-INF/neoforge.mods.toml` (values are substituted from `gradle.properties`)

## Conventions

- All mod id, name, version, and dependency ranges live in `gradle.properties` — change them there, not in mods.toml.
- Register content with `DeferredRegister` on the mod event bus from the `PlayerAbilities` constructor.
- Assets go under `src/main/resources/assets/player_abilities/`.

## Dev-only test content

Test abilities used to exercise the framework in dev but NOT shipped live under:
- Package `net.silvertide.player_abilities.dev`
- Asset namespace `player_abilities_dev` (`src/main/resources/assets/player_abilities_dev/`)

The `jar` task excludes both (see `build.gradle`). They compile with the rest and load in `runClient`/`runServer` (dev runs use `build/classes` + `build/resources`, not the jar), but are absent from the published jar. This is only safe because **no shipped code references the dev package** — `dev.DevAbilities` self-registers via an `@EventBusSubscriber` + `RegisterEvent` listener (found by annotation scan in dev, simply absent in production). Put new throwaway/test abilities here; graduate one to `content/` + the `player_abilities` namespace only when it's meant to ship.

## Build & run

- `./gradlew build` — build the mod jar (output in `build/libs/`).
- `./gradlew runClient` / `./gradlew runServer` — launch a dev instance.

---

# Reusable Engineering Standards

The sections below are project-agnostic. Copy this block (everything below the `---` separator) into any other project's `CLAUDE.md` unchanged to apply the same standards there.

## Code Style

**Never write comments.** No inline `//` comments, no `/* */` blocks, no javadoc, no leading explanatory headers on methods or fields. Code must be self-documenting through naming alone.

- Variable names describe what the value *is* (e.g. `armorCoveragePercent`, not `acp` with a comment).
- Method names describe what they *do* and under what conditions (e.g. `applyMultiplierIfAttackerIsPlayer`, not `applyBonus` with a comment explaining the player check).
- Extract a well-named helper method instead of writing a comment to explain a block.
- Constants get descriptive names that encode their meaning and unit (e.g. `KNIGHTMETAL_BONUS_DAMAGE_AT_FULL_ARMOR`, not `MAX` with a `// 2.0 vs fully-armored target` comment).
- If a name would need a comment to explain it, rename it until it doesn't.

Existing files may still contain comments and javadoc — leave them in place when editing unrelated code, but do not add new ones and prefer to delete obsolete ones when touching the surrounding code.

**Never leave dead code.** No unused methods, fields, classes, parameters, or imports. No "escape hatch" or "just in case" code. No commented-out blocks. If it's not called, delete it — the git history is the archive.

## Code Review

When asked to review code, do a "pass", check for issues, or otherwise audit a recent change, do **two** passes in order:

1. **Self-audit first.** Read the diff yourself. Fix the obvious — dead code, comments, naming, anything that violates the Code Style rules above. Report findings.
2. **Then spawn an independent reviewer** via the `/code-review` skill or a fresh agent. Give it only the diff and the goal, no context about why you made the choices you did. That catches the bugs you would otherwise rationalize away.
3. **Write to audit.md** Write the findings from the audit to audit.md in the claude_reference folder so we can checkmark them as we complete them.
4. **Project Problems check** by running a whole project search in the problems / project tab. Have the user download and put this file into the claude_reference/problems to check. Ask before deploys if we should do this.
   Don't skip step 2 because step 1 looked clean — the value of the independent reviewer is exactly that it doesn't share your blind spots.

## Version Control

**The user handles commits in git.** Never run `git add`, `git commit`, or `git push` — and don't suggest doing so — unless the user explicitly asks. Wrap up work by reporting what changed; staging and pushing are the user's job.

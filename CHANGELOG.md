1.5.0
---
- Marks: a new API for putting marks on any living entity, such as a hunter's mark on a hostile or a mark for death. Several marks can sit on one entity at once, each player's mark is tracked separately by default, and a mark type can instead be shared so everyone builds the same one.
- Marks can stack. One ability can refresh a mark without adding a stack while another adds stacks. A mark type can be consumed when it reaches max stacks, and can lose stacks one at a time instead of expiring all at once.
- Mark visuals: each mark type has a colour and can show a glowing outline (visible through walls), faint particles, and stack pips above the entity's head. Outline and particles can each be shown to everyone, only to the player who applied the mark, or to no one.
- A mark type can limit how many targets one player has marked at a time; marking another target removes the oldest mark.
- API: register a `Mark` in the `player_abilities:marks` registry and use `MarkAPI` (`apply`, `applyStacks`, `addStacks`, `setStacks`, `consume`, `remove`, `hasMark`, `getMark`, `getMarks`, `getStacks`). Override hooks on `Mark` to react: `onApplied`, `onTick`, `onStacksChanged`, `modifyIncomingDamage`, `onDamageTaken`, `onDeath` and `onEnded` (expired, removed, target died, or consumed). `MarkApplyEvent` can be cancelled to make an entity immune, and `MarkEndedEvent` fires when a mark ends.
- Marks are not saved: they are lost when the entity unloads, changes dimension or logs out, and on server restart.

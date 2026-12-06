1.3.0
---
- Pinned abilities: pin up to 8 active abilities and the ability wheel opens on a Pinned page holding just those. Right-click an ability on the wheel, or click it in the abilities screen, to pin or unpin it. Newly learned active abilities are pinned automatically as long as every active you already know is pinned and there is room, so existing characters keep the full wheel until they pin something themselves.
- Reorder pins from the ability wheel: hover any ability and press 1-8 (top row or numpad) to move it to that pin slot. Each sector on the Pinned page shows its slot number. If the slot is taken the two abilities swap places; an unpinned ability is pinned into that slot.
- Quick cast: four new keybinds (unbound by default) cast pinned abilities 1-4 directly without changing the selected ability.
- Bound quick cast keys show as a strip of small cells above the selected ability on the HUD, labelled with their slot number (1-4), with cooldown shading and seconds remaining.
- Charged and channeled abilities are now hold-to-use: hold the use key (or a quick cast key) for the duration. Letting go early cancels a charge and ends a channel. Holding the key no longer rapidly restarts and cancels the ability. Pressing another use key mid-use ends the current one and starts the new one.
- The ability wheel now shows its pages as labelled tabs above the wheel. Scroll, click a tab, or use the arrows to switch. The wheel now updates while open if your abilities or pins change.
- The cycle key steps through pinned abilities when any are pinned.
- API: `AbilityAPI.use(player, ability)` uses a specific granted ability regardless of the selection, and `AbilityAPI.releaseUse(player)` ends the use in progress the way letting go of the key does.

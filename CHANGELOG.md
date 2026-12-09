1.6.0
---
- Ability charges: an active or triggered ability can hold several uses, such as three dashes, that recharge one at a time. Set it in code with `getMaxCharges` or from a datapack with `max_charges` (per level, like `cooldown_ticks`). Abilities with one charge work exactly as before. Kill and damage-taken requirements apply once every charge is spent.
- The HUD and quick-cast slots show how many charges are left, with a thin bar for the charge that is recharging. The full cooldown shade only appears once every charge is spent. The Ability Book shows an ability's charges and how many are ready.
- API: `AbilityAPI.getCharges`, `getMaxCharges` and `addCharges` (refund charges, e.g. on a kill). `setCooldown` now locks out every charge (later charges still recharge at the normal rate), and `setCooldown` with 0 refills them. `reduceCooldown` shortens the charge that is recharging.
- You can now pin 9 abilities instead of 8, and every pin slot has its own quick-cast keybind (Quick Cast Pinned Ability 1-9, unbound by default). The quick-cast strip on the HUD shows every bound slot.

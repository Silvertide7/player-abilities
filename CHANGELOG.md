1.4.0
---
- Resource attribute grants: an ability that holds a resource can grant attributes based on how full it is. A grant switches on once the resource reaches its threshold (a pip count, or a fraction like "half" or "full") and can scale up to a larger amount at max, e.g. +10% move speed from 5 pips rising to +30% at 10. Bonuses update as the resource rises and decays, and are removed when it empties. Several grants on the same attribute stack, so a bonus can be tiered.
- Datapack config: new `resource_attribute_grants` key with `attribute`, `operation`, `threshold`, `amount`, and optional `amount_at_max` (leave it out for a flat bonus at the threshold). `threshold`, `amount` and `amount_at_max` can be set per level. A flat threshold above the resource's max never applies, and the server log warns about it, as it does for attributes players don't have.
- API: override `Ability.getResourceAttributeGrants(level)` and return `ResourceAttributeGrant`s; `ResourceAttributeGrant.atThreshold(...)` builds a flat threshold bonus.
- Fixed passive attribute bonuses on modded attributes whose id contains a `/` never being removed when the passive was lost or disabled.

1.2.0
---
- Abilities can now spend ability resources: an active or triggered ability can declare a resource cost that names another ability's resource, the amount it needs and the amount it spends. It will not fire without enough, and a charged or channeled use is interrupted if the resource has run short by the time it finishes. The amount is spent after it fires, so the ability can read the resource to scale its effect.
- Each amount is either a flat value (AbilityResourceAmount.flat) or a share of the resource's max: AbilityResourceAmount.TENTH, QUARTER, HALF, THREE_QUARTERS or FULL.
- Add AbilityAPI.meetsResourceCost and payResourceCost so passives and addon code can check and spend the same costs.
- The ability book tooltip lists what an ability requires and costs.
- Creative players ignore the costs abilities declare.
- Each ability's resource cost can be overridden per level in its datapack config under "resource_cost" with required and consumed. Each is a whole number or one of "tenth", "quarter", "half", "three_quarters", "full".

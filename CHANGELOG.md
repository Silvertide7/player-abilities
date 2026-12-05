1.2.1
---
- Add AbilityAPI.getResourceMaxValue, which returns a resource's max for a player at their current level with any datapack override applied, or 0 if they cannot hold it.
- Fix ability levels staying out of date on the client after a datapack reload raised an ability's max_level.

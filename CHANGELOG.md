1.0.10
---
- Add AbilityAPI.reduceCooldown so addons can shorten a running cooldown.
- Add ability resources: an ability can declare a meter that builds up, holds, then decays. It shows as pips or a bar below the crosshair and is never saved.
- New client config resource_position (crosshair, hotbar or off) moves or hides the meter.
- Each ability's resource max value, hold time and decay interval can be overridden per level in its datapack config under "resource".
- Add /playerabilities resource get|set|add for testing resources.

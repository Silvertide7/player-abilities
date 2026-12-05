1.1.0
---
- Add AbilityAPI.reduceCooldown so addons can shorten a running cooldown.
- Add ability resources: an ability can declare a meter that builds up, stays full for its hold time after the last gain, then loses one point per decay interval, with the top point visibly draining before it drops. It shows as pips or a bar below the crosshair and is never saved.
- New client config resource_position (crosshair, hotbar or off) moves or hides the meter.
- Each ability's resource max value, hold time and decay interval can be overridden per level in its datapack config under "resource". Set hold_ticks to 0 to start draining straight away.
- Add /playerabilities resource get|set|add for testing resources.
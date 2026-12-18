# NTNHCore

Nuclear Tech: New Horizons modpack core mod for Minecraft 1.7.10.

## Modules

NTNHCore uses a module system where features are implemented as self-contained modules, each with its own config section in `ntnhcore.cfg`.

Each module can be enabled or disabled via the `modules` category in the config:

```
modules {
    B:enable_antipenis=true
    B:enable_coloredhearts=true
    B:enable_betterplacement=true
    B:enable_gravitygunfix=true
}
```

Module-specific settings appear under their own subcategory and are present in the config file regardless of whether the module is enabled.

### AntiPenis

The server checks for a freestanding row of three blocks with two more stacked above the middle. It accepts either horizontal direction and any placement order. All five blocks must be matching, breakable full cubes without tile entities, placed by one player within ten seconds.

To avoid catching unfinished bases, the server waits three seconds after the last placement, rechecks the blocks and the space around them, and skips builds with other recent placements by the builder within four blocks. Continuing to build resets the check. An isolated decoration with the exact same shape can still trigger it.

When triggered, the five blocks lift off, chase the builder and fire snowballs. After the volley the structure disappears and a lethal lightning strike targets the builder, including in creative mode. The removal is final once the flight launches: if the builder leaves the world mid-flight, the blocks are not restored and the strike lands when they next appear in any world (until the server restarts). Placements only count while the block stays unchanged, so blocks moved in by pistons or swapped by other mods never trigger it. The lightning cannot start fires or hit bystanders. Set `enable_antipenis=false` on the server and restart to disable detection.

### ColoredHearts

Custom colored health bar overlay with support for poison/wither tints, absorption, regeneration bounce, low-health shake, and >240 HP glow overlays.

- No additional config options (controlled by module enable toggle)

### BetterPlacement

Snappier block placement by removing the right-click delay when moving the cursor to a new location.

- `creativeOnly` - only apply in creative mode
- `forceNewLoc` - require cursor movement between successive placements

### GravityGunFix

Makes GravityGun break and place blocks by default instead of moving their tile entity NBT, which broke a bunch of stuff like multiblocks. Contents are kept for blocks that keep them when mined, and dropped otherwise. Also lets extra blocks be grabbed.

- `maxBreaks` - how many times to break a block that turns into another one, like assembled multiblock parts
- `superchargedPulling` - let the supercharged gun pull chests and `grabbableBlocks` from a distance, like it could for other blocks
- `keepDataBlocks` - blocks that keep all of their data when moved (e.g. chests), supports `*` as a wildcard
- `grabbableBlocks` - blocks that can be grabbed even though they aren't full blocks (e.g. drawers, hoppers and shulker boxes), supports `*` as a wildcard

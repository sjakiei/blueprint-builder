# Blueprint Builder — Design (MVP)

Forge 1.20.1 mod, mod id `blueprintbuilder`. Copies the **shell** of a room (walls, floor, ceiling, with configurable depth) into a reusable blueprint item, and builds that shell block by block from a builder block that pulls materials from touching containers.

Built server-safe from day one: the server does all world/inventory work, the client only renders outlines and GUIs, and every GUI action is a packet that the server validates.

---

## 1. Items and blocks

| Thing | Type | Purpose |
|---|---|---|
| Architect's Wand | Item | Select a box, configure copy settings, write a blueprint |
| Blank Blueprint | Item | Consumed by the wand when copying |
| Blueprint | Item (NBT) | Holds the captured shell; never consumed by building |
| Blueprint Builder | Block + block entity + GUI | Places a blueprint in the world, block by block |

### Recipes

- **Architect's Wand**: diamond / redstone / iron ingot, stacked vertically (diamond on top).
- **Blank Blueprint**: paper + lapis lazuli, shapeless.
- **Blueprint copy**: Blueprint + Blank Blueprint, shapeless → 2 identical Blueprints.
- **Blueprint Builder**:
  ```
  IB RB IB
  RB DB RB
  IB DS IB
  ```
  IB = iron block, RB = redstone block, DB = diamond block, DS = dispenser.

---

## 2. Architect's Wand (copying)

### Selection
1. Right-click a block → corner 1. A live outline follows the block you look at.
2. Right-click the diagonally opposite block → corner 2. Click the **outer** corners so the walls are inside the box.
3. Shift+right-click → opens the wand UI.

The order of the two corners doesn't matter; min/max is computed.

### Wand UI
One screen that holds all wand settings, so future settings have a place:
- **Wall thickness** (default 1): how many layers inward from the 4 side faces are copied.
- **Floor thickness** (default 1) and **ceiling thickness** (default 1): the same for the bottom and top. Kept separate because floors and ceilings often have a different depth than walls (light recesses, beams).
- **Name** field.
- **Clear selection** button.
- **Save blueprint** button. Enabled when both corners are set, the size is within the configured maximum, and a Blank Blueprint is in your inventory. Consumes one Blank Blueprint and gives one Blueprint.

While a selection exists, the outline shows **two** boxes: the outer box and the inner "hollow" box, so you see exactly which layers will be copied.

### What gets captured
- Every non-air block within the shell layers, with its full block state (facing, half, slab type, axis, etc.).
- Air is not stored and is never placed.
- **Not captured**: anything in the hollow interior, block entity contents (chest items, sign text, etc.), entities (item frames, armor stands).
- Waterlogged blocks are stored without water.
- Blocks that have no item form (fire, portals, etc.) are skipped.

### Tooltip of a Blueprint
Name, size (X×Y×Z), number of blocks.

---

## 3. Blueprint Builder (building)

### Placement
- The builder faces the direction you were looking when you placed it; the face with the white arrow points that way. Place it at the edge of the area and "aim" it into the area.
- A newly inserted blueprint starts directly on the arrow side of the builder, centred on it, bottom aligned with the builder's Y level.
- The GUI has **6 arrows** (up, down, north, east, south, west) that move the blueprint 1 block per click.
- **Rotate** (90° clockwise, keeps the centre in place) and **Mirror** (flips east-west, combine with Rotate for the other axis) buttons. Stairs, logs, doors etc. rotate/mirror correctly via vanilla `BlockState.rotate`/`mirror`.
- An outline box in the world shows where the blueprint will go. It's visible to everyone near the builder.
- Maximum distance between the builder and the blueprint is configurable (default 32 blocks).

### Builder GUI
- Blueprint slot.
- Arrows, rotate, mirror.
- **Start / Pause** button.
- **Status panel**: idle / building (progress %) / paused + reason.
  - **Missing materials**: item icons of the blocks it needs to continue. No counts.
  - **Blocked**: position(s) of blocks in the way. Those positions are also highlighted in the world outline.

Positioning controls are locked while building. You have to pause first. Moving, rotating or mirroring resets the progress to 0: blocks that were already placed stay where they are, and the next Start builds the whole blueprint at the new spot.

### Before starting: area check
The builder checks every position of the blueprint. A position is **free** when it is:
- air, or
- in the block tag `blueprintbuilder:free_to_replace` (default: short grass, tall grass, fern, large fern, dead bush, snow layer).

Everything else is **blocked**, including water, lava, crops, flowers and vines. If anything is blocked, the build won't start and the GUI shows the positions.

The tag can be edited through a datapack, so you can add or remove blocks without code changes.

### While building
- Order: layer by layer, bottom to top, so you can watch it rise. Within a layer, full blocks go first and attached things (torches, lanterns, stairs, slabs) after them, so they have something to hang on.
- Positions that already contain the right block (built earlier, or placed by hand) are skipped without using materials.
- Speed: fixed, from server config (default 1 block per 2 ticks = 10 blocks/second).
- Per block:
  1. Position no longer free → **pause** (reason: blocked, show the position).
  2. Find the required item in touching containers → none found → **pause** (reason: missing materials, show the item).
  3. Ask claim/protection mods whether the owner may place there → refused → **pause** (reason: no permission).
  4. Take the item(s) and place the block with the correct state.
- When paused because of missing materials, the GUI shows the icons of every block type still needed that none of the touching containers has. The builder rechecks every second and resumes automatically once the items show up. A blocked pause needs the player to clear the spot and press Start again.
- Progress is saved, so building continues after a server restart or when the chunk reloads.

### Materials
- Pulled from **any container directly touching the builder** (all 6 sides): chests, barrels, Sophisticated Storage, and any modded storage. Technically: every block entity that exposes Forge's `IItemHandler` capability, which is the shared "this is an inventory" interface you were thinking of.
- The builder itself has no material inventory. Only the blueprint slot.
- Block → item mapping uses the block's own item (`Block.asItem()`), with special cases:
  - Double slab → 2 slabs.
  - Doors, beds, tall flowers → placed as one item, both halves placed together.

### Chunk loading
The builder only works while its chunk and the target area are loaded. It doesn't load chunks itself in the MVP.

---

## 4. Multiplayer

- The server places blocks and moves items. The client draws outlines and GUIs.
- GUI buttons use vanilla's container-button packet (the same one the enchanting table uses), so the server only accepts them from a player who has that builder's GUI open. The server also refuses moves while the builder is running.
- Blocks are placed through a **fake player owned by the person who placed the builder**, so claim mods like FTB Chunks block building in someone else's claim. A refused placement pauses the builder with the reason "no permission".
- Blueprint data lives in the item's NBT (block-state palette + compact index list). A 64³ shell at thickness 1 is about 24k blocks, which fits easily.

---

## 5. Config

Server config, per world in `<world>/serverconfig/blueprintbuilder-server.toml` (synced to clients). For pack-wide defaults, put a copy in the instance's `defaultconfigs/` folder; new worlds copy it from there.

| Key | Default | Meaning |
|---|---|---|
| `maxBlueprintSize` | 64 | Max size per axis for a selection |
| `maxThickness` | 8 | Max wall/floor/ceiling thickness in the wand UI |
| `ticksPerBlock` | 2 | Build speed |
| `maxBuildDistance` | 32 | Max offset of the blueprint from the builder |

---

## 6. Out of scope for the MVP (possible later)

- Energy (FE) cost or fuel
- Speed upgrades
- Ghost-block preview (MVP is outline only)
- Automatic room detection (flood fill)
- Ctrl+scroll to adjust a face of the selection box
- Export/import of blueprints as files; importing Create schematics
- Handheld building straight from the player inventory
- Pulling from storage networks (AE2, Refined Storage) other than through a touching interface block
- Chunk loading

---

## 7. Milestones (status: all in v0.1.0, untested in-game)

1. **Project setup**: Forge 1.20.1 MDK in the new repo, mod id, items/block registered with textures and recipes, `docs/SETUP.md`.
2. **Wand selection**: corner clicks, live outline rendering, inner/outer box.
3. **Wand UI + capture**: settings screen, packets, shell capture into the Blueprint item, tooltip, copy recipe.
4. **Builder block + GUI**: blueprint slot, positioning (arrows, rotate, mirror), world outline, range limit.
5. **Build engine**: area check, block-by-block placement, pulling from touching containers, pause states + status panel, saving progress.
6. **Server hardening**: fake-player placement (claims), packet validation, test on a dedicated server, config.
7. **Docs + release**: README, `docs/SETUP.md`, ADRs (blueprint storage format, fake-player placement), jar into the pack.

---

## 8. Decisions (see `docs/adr/`)

- **Shell = configurable layer depth per face group** (walls / floor / ceiling) instead of auto-detection: predictable and works with pillars and recesses.
- **Never break blocks**: the builder refuses or pauses instead of destroying anything.
- **Blueprint data in item NBT**: simple, works with copying/trading items, no world-saved-data lookups needed at this size.
- **Placement via owner fake player**: respects claim/protection mods for free.

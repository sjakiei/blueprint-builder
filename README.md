# Blueprint Builder

Forge 1.20.1 mod for the "FTB Presents Architect's Exodus" modpack. Copy the **shell** of a room (walls, floor, ceiling, with the depth you choose) into a blueprint, and let the Blueprint Builder rebuild it block by block from the chests next to it. The inside of the room is never copied: that's yours to fill.

## How to use

1. **Copy.** Hold the **Architect's Wand**. Right-click one outer corner of the room, then the diagonally opposite outer corner. A yellow box shows the selection, a blue box shows the hollow inside that won't be copied.
2. **Settings.** Shift+right-click to open the wand UI. Set wall, floor and ceiling thickness, so pillars and light recesses are included. Give the blueprint a name and press **Save blueprint**. This uses one **Blank Blueprint**.
3. **Build.** Place a **Blueprint Builder** at the edge of the empty area, looking into the area. The arrow face points where the room goes. Put chests (or barrels, Sophisticated Storage, anything with an inventory) directly against the builder and fill them with the materials.
4. Right-click the builder, insert the blueprint, and move it with the arrow buttons (N/E/S/W/Up/Down), **Rotate** and **Mirror** until the outline sits where you want it. Press **Start**.

The builder never breaks anything. If something is in the way, it won't start and shows where (red boxes in the world). If materials run out, it pauses, shows which blocks it needs, and continues by itself once they're in a chest.

Blueprints are never used up. Craft a Blueprint with a Blank Blueprint to copy it.

## Recipes

| Item | Recipe |
|---|---|
| Architect's Wand | Diamond / redstone / iron ingot, stacked vertically |
| Blank Blueprint | Paper + lapis lazuli (shapeless) |
| Blueprint copy | Blueprint + Blank Blueprint (shapeless), you keep the original |
| Blueprint Builder | Iron blocks in the corners, redstone blocks on the sides, diamond block in the centre, dispenser bottom-middle |

## Docs

- [docs/SETUP.md](docs/SETUP.md): building, running, testing
- [docs/DESIGN.md](docs/DESIGN.md): what the mod does and why, in detail
- [docs/adr/](docs/adr/): decisions

## License

MIT, see [LICENSE](LICENSE).

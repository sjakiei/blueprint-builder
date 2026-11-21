# Setup

## 1. From fresh clone to a running game

Requirements: JDK 17 (the Gradle toolchain finds it if installed; on Windows set `JAVA_HOME=C:/Program Files/Java/jdk-17` if Gradle picks a newer JDK), internet access for the first build.

```bash
./gradlew build        # builds build/libs/blueprintbuilder-forge-1.20.1-<version>.jar
./gradlew runClient    # dev Minecraft with Forge and this mod
./gradlew runServer    # dedicated dev server (accept the EULA in run/eula.txt first)
```

The first run downloads and decompiles Minecraft, which takes several minutes. In IntelliJ: *Open* the folder, let Gradle import, then run `genIntellijRuns` once for run configurations.

To use the mod in the modpack, copy the jar from `build/libs/` into the instance's `mods/` folder and remove the older jar.

## 2. Environment variables

None.

## 3. Test data

None needed. `runClient` makes a dev world in `run/` (git-ignored). Use creative mode: the wand doesn't need Blank Blueprints there.

## 4. External dependencies

| Dependency | Source | Why |
|---|---|---|
| Minecraft Forge 1.20.1-47.4.20 | maven.minecraftforge.net | Mod loader |

No other mods are needed. Integration with other mods goes through Forge, without compile-time dependencies:
- **Storage mods** (Sophisticated Storage, etc.) work because the builder reads every neighbour that exposes Forge's `IItemHandler` capability.
- **Claim mods** (FTB Chunks, etc.) work because every placement first fires Forge's `BlockEvent.EntityPlaceEvent` with a fake player that has the builder owner's UUID (see [ADR 0004](adr/0004-placement-through-owner-fake-player.md)).

The Gradle wrapper uses 8.14.3 (the MDK's 8.8 download kept timing out); ForgeGradle 6 works fine with it.

## Code map

| Package | What |
|---|---|
| `blueprint` | `Blueprint` (data + NBT format), `ShellShape` (which cells are shell), `Placement` (rotate/mirror), `BlockRules` (what is captured, item cost, two-block blocks, what counts as free) |
| `item` | `ArchitectsWandItem` (selection + capture), `BlueprintItem`, `BlueprintCopyRecipe` |
| `builder` | `BuilderBlock`, `BuilderBlockEntity` (all building logic, server only), `BuilderMenu`, `BuildStatus` |
| `client` | `WandScreen`, `BuilderScreen`, `OutlineRenderer` (selection and build-area boxes) |
| `network` | `WandPacket`, the only custom packet; builder buttons use vanilla's container-button packet |

Config: `ServerConfig`, a per-world server config (`<world>/serverconfig/blueprintbuilder-server.toml`). The free-to-replace block list is the block tag `blueprintbuilder:free_to_replace` (`src/main/resources/data/blueprintbuilder/tags/blocks/`).

Textures are generated pixel art; replace the PNGs in `src/main/resources/assets/blueprintbuilder/textures/` with your own whenever you like.

## 5. Testing a change

In `runClient`, creative world:

1. **Copy**: build a small room (e.g. 7x5x7 stone with a 2-deep pillar on one wall, a door, a torch, stairs). Right-click two outer corners with the wand. Shift+right-click, set walls to 2, save. Check the tooltip (size, block count).
2. **Copy recipe**: craft the blueprint with a blank blueprint; you should keep the original and get a copy.
3. **Build**: place the builder looking at an empty flat area, put a chest against it with the materials, insert the blueprint. The cyan outline should appear on the arrow side.
4. Move it with the arrows, rotate, mirror. Check doors/stairs face correctly after building.
5. **Blocked**: put a block inside the outline, press Start: it should refuse and show a red box.
6. **Missing**: leave out one material: the builder pauses with that block's icon, and continues by itself when you add it.
7. **Restart**: quit mid-build and reload the world; it should continue.
8. **Server**: run `runServer`, connect with `runClient` (multiplayer → `localhost`) and repeat 3–6.

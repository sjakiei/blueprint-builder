# 0003: Blueprint data lives in the item NBT

Date: 2026-11-21. Status: accepted.

## Context
A blueprint has to be stored somewhere and should be copyable and shareable between players.

## Decision
The blueprint is stored in the Blueprint item's NBT: a block-state palette (index 0 = air) plus one bit-packed palette index per shell cell, in the fixed order of `ShellShape` (y, then z, then x). Positions are not stored; they follow from the size and thicknesses. Block-entity contents (chest items, sign text) and entities are not stored.

The builder's client sync only sends size, name and status, never the blueprint itself.

## Reasoning
- Simple: copying a blueprint is copying an item; no world-saved data or IDs that can go stale.
- Small: a 64x64x64 shell at thickness 1 is ~24k cells at a few bits each, a few dozen KB.
- Risk: very large blueprints with high thickness (e.g. 64³ at 8 thick, ~150k cells) make big item NBT, which is synced with the player's inventory. If that becomes a problem, move the data to world saved data with the item holding an ID.

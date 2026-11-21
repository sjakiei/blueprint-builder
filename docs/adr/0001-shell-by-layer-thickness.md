# 0001: Copy the shell by layer thickness, not by detection

Date: 2026-11-21. Status: accepted.

## Context
Rooms are copied as walls, floor and ceiling only; the inside is left for the player to fill (machines etc.). The temple walls have depth: pillars sticking inward and recesses for lights. We needed a way to decide which blocks belong to the "shell".

## Decision
The wand selects a box with two corners. The shell is everything within `wall` layers of the four sides, `floor` layers of the bottom and `ceiling` layers of the top. All three are set in the wand UI (default 1, max from config). Air inside the shell is not stored and never placed.

## Reasoning
- Predictable: the outline shows the outer and inner box, so you see exactly what is copied.
- Works for pillars and recesses by picking the deepest layer you need.
- Auto-detection (flood-filling the air inside) is fragile with doorways and windows; it's a possible later feature.
- Trade-off: with a thick wall setting, anything standing against the wall inside that depth is copied too.

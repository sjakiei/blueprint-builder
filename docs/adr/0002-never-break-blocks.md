# 0002: The builder never breaks blocks

Date: 2026-11-21. Status: accepted.

## Context
A builder that replaces whatever is in its way can destroy builds or items by accident.

## Decision
The builder only places into air or blocks in the tag `blueprintbuilder:free_to_replace` (short/tall grass, ferns, dead bush, snow layer by default; editable by datapack). Anything else, including water, crops, flowers and vines, counts as in the way. Before starting, the whole remaining area is checked; if anything is in the way, it refuses and shows where. If something appears mid-build, it pauses on that spot.

Positions that already hold the target block are treated as done and skipped without using materials.

## Reasoning
Safety over convenience; the player clears the area themselves. Skipping already-present blocks makes resuming after a restart, and pre-building parts by hand, work naturally.

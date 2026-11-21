# 0004: Placement goes through a fake player with the owner's UUID

Date: 2026-11-21. Status: accepted.

## Context
On a server with FTB Chunks (or other claim mods), the builder must not build inside someone else's claim.

## Decision
The builder remembers who placed it. Before every placement it fires Forge's `BlockEvent.EntityPlaceEvent` with a `FakePlayer` carrying the owner's UUID and name. If any mod cancels it, the builder pauses with "No permission" and highlights the position.

## Reasoning
Every claim/protection mod already listens to that event, so this works without depending on any specific mod. FTB Chunks treats fake players by UUID by default, so the owner can build in their own (and their team's) claims.

---
title: Bosses
---

## Bosses addon

Craft the Customer Bosses Addon by surrounding a Customer Spawner with eight
emeralds. Place it next to a Customer Spawner or another addon connected to one.

Use the arrows to choose a spawner level. Set **Bosses of types:**
to a number from 0 to 99, and use the five rows to choose boss types. Set
a row to **None** to leave it out of the boss selection. Each row has an optional
**Bonus** slot for the item stack the boss will drop when satisfied. Breaking
the addon drops the bonus items stored across all levels.

The addon saves these settings. Boss spawning and bonus payouts are planned
for a later update.

## Rory

Rory is listed as **Rory - Everything on the menu!** and appears in game as
**Rory**.

## Robin

Robin is listed as **Robin - This one's on me!** and appears in game as
**Robin**.

## Landry

Landry is listed as **Landry - I want more!** and appears in game as **Landry**.

## Mod integration

Mods can register a `CustomerBossProvider` in `CustomerBossRegistries.bosses()`
during initialization. Each provider supplies a translated `getDisplayName()`
component for the selection list and creates a `CustomerBoss` for a newly
spawned customer. A boss can override the customer's name, profession,
appearance, goals, and offers.

Rory's provider ID is `customers:rory` and his profession ID is
`customers:customer_boss_rory`.

Robin's provider and profession both use the ID `customers:customer_boss_robin`.

Landry's provider and profession both use the ID `customers:customer_boss_landry`.

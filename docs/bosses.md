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

When a boss is due, the next customer that spawns takes on a randomly selected
enabled boss type. Players connected to the spawner see a red
**BOSS INCOMING!** title for the length of the timpani sound. In Continuous and
Manual modes, the Bosses addon measures
progress through the spawner's day (05:00 to 19:00) or night (19:00 to 05:00).
Bonus payouts are planned for a later update.

Bosses using the default villager appearance look 25% larger. While buying,
their collision box also grows by 25% when there is room, making them easier
to click. It returns to normal when buying ends. Wanted items follow the
height of the box.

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
component for the selection list. Its `upgradeToBoss(customer)` method returns
a `CustomerBoss` for the newly spawned customer. The addon applies that boss,
which can override the customer's name, profession, appearance, goals, and
offers.

Rory's provider ID is `customers:rory` and his profession ID is
`customers:customer_boss_rory`.

Robin's provider and profession both use the ID `customers:customer_boss_robin`.

Landry's provider and profession both use the ID `customers:customer_boss_landry`.

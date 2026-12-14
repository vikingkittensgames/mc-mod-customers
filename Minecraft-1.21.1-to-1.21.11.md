# Minecraft 1.21.1 to 1.21.11

## Render Types

Minecraft 1.21.1 constructs the translucent-no-depth render type from
`RenderStateShard` state and the block vertex format. Minecraft 1.21.11 uses
the newer `RenderSetup` and render-pipeline API. `RenderCUtils` keeps this
version difference outside display-case functionality.

## Villager profession IDs

Appearance code uses `CustomersVillager.getProfessionId()` to read the entity's current profession.
In 1.21.1, `VillagerData` exposes the profession value, so `VillagerCUtils` looks it up in the registry.
In 1.21.11, the profession is a holder that provides its registry key.

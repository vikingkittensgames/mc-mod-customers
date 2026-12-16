# Villager profession textures

Run `.\villagers\prepare.ps1` from the repo root to download Ewan Howell’s
[Java Edition villager template](https://github.com/ewanhowell5195/cemTemplateModels/blob/main/assets/minecraft/optifine/cem/villager.jem)
and extract the reference PNGs and hat metadata from the installed Minecraft
client. Pass `-ClientJar <path>` if your launcher stores it elsewhere.

1. Open `reference/villager.jem` in Blockbench desktop. If the texture is
   missing, import `reference/villager.png`.
2. In Paint mode, select the base texture and enable texture layers. Use
   **Import Layer** to add a PNG from `reference/type/`, then one from
   `reference/profession/`, then one from `reference/profession_level/`.
   For a new profession, create a transparent layer above the biome layer.
3. Save the layered project as a `.bbmodel` in `villagers/`. Select the
   profession layer to paint on the model.
4. To export a profession PNG, hide the base, biome, and badge layers and
   export the visible texture as a transparent 64 × 64 PNG.

Minecraft can hide the biome hat based on the biome and profession
`.png.mcmeta` files. Check those files when previewing hats and verify
your chosen combination in game.

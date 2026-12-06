package com.vikingkittens.mc.customers.common;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import com.mojang.serialization.JsonOps;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpawnerPresetItemsTest {
    @Test
    void matchesModPresenceAndNestedAlternatives() {
        CompoundTag preset = read("""
                {"conditions":[{"type":"customers:or","values":[
                  {"type":"customers:mod_loaded","modid":"farmersdelight"},
                  {"type":"customers:not","value":{"type":"customers:item_exists","item":"minecraft:wheat"}}
                ]}]}
                """);
        assertFalse(ConditionUtils.matches(preset, new ConditionUtils.Context(mod -> false, item -> true)));
        assertTrue(ConditionUtils.matches(preset, new ConditionUtils.Context(mod -> true, item -> true)));
        assertTrue(ConditionUtils.matches(preset, new ConditionUtils.Context(mod -> false, item -> false)));
    }

    @Test
    void removesMissingOffersAndConditionsAndPreservesRemainingOrder() {
        CompoundTag settings = read("""
                {"items":[
                  {"item":{"id":"missing:food"}},
                  {"item":{"id":"minecraft:wheat"},"cost":{"id":"missing:payment"}},
                  {"item":{"id":"minecraft:carrot"},"conditions":[
                    {"type":"customers:item_exists","item":"minecraft:carrot"}
                  ]},
                  {"item":{"id":"minecraft:potato"}}
                ]}
                """);
        var context = new ConditionUtils.Context(mod -> false, id -> id.getNamespace().equals("minecraft"));
        var offers = SpawnerPresetItems.resolve(settings, context).getList("items", Tag.TAG_COMPOUND);
        assertEquals(2, offers.size());
        assertEquals("minecraft:carrot", offers.getCompound(0).getCompound("item").getString("id"));
        assertFalse(offers.getCompound(0).contains("conditions"));
        assertEquals("minecraft:potato", offers.getCompound(1).getCompound("item").getString("id"));
    }

    @Test
    void replacesMilkAndRemovesAnExcludedCustomerRow() {
        CompoundTag settings = read("""
                {"level_settings":[{"rows":[
                  {"items":[{"id":"minecraft:wheat","conditions":[
                    {"type":"customers:mod_loaded","modid":"other"}
                  ]}]},
                  {"items":[
                    {"id":"minecraft:milk_bucket","conditions":[
                      {"type":"customers:not","value":{"type":"customers:item_exists","item":"farmersdelight:milk_bottle"}}
                    ]},
                    {"id":"farmersdelight:milk_bottle"}
                  ]}
                ]}]}
                """);
        var bottle = ResourceLocation.parse("farmersdelight:milk_bottle");
        var context = new ConditionUtils.Context(mod -> false, id -> id.equals(bottle));
        var rows = SpawnerPresetItems.resolve(settings, context).getList("level_settings", Tag.TAG_COMPOUND)
                .getCompound(0).getList("rows", Tag.TAG_COMPOUND);
        assertEquals(1, rows.size());
        var items = rows.getCompound(0).getList("items", Tag.TAG_COMPOUND);
        assertEquals(1, items.size());
        assertEquals(bottle.toString(), items.getCompound(0).getString("id"));
    }

    private static CompoundTag read(String json) {
        return CompoundTag.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }
}

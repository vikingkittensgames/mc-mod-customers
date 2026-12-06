package com.vikingkittens.mc.customers.common;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

final class SpawnerPresetItems {
    private SpawnerPresetItems() {}

    static CompoundTag resolve(CompoundTag settings, ConditionUtils.Context context) {
        CompoundTag resolved = settings.copy();
        if (resolved.contains("items", Tag.TAG_LIST)) {
            resolved.put("items", supplierOffers(resolved.getList("items", Tag.TAG_COMPOUND), context));
        }
        for (Tag tag : resolved.getList("level_settings", Tag.TAG_COMPOUND)) {
            CompoundTag level = (CompoundTag) tag;
            if (level.contains("rows", Tag.TAG_LIST)) {
                level.put("rows", customerRows(level.getList("rows", Tag.TAG_COMPOUND), context));
            }
        }
        return resolved;
    }

    private static ListTag supplierOffers(ListTag offers, ConditionUtils.Context context) {
        ListTag resolved = new ListTag();
        for (Tag tag : offers) {
            CompoundTag offer = (CompoundTag) tag;
            if (!ConditionUtils.matches(offer, context) || !itemExists(offer.getCompound("item"), context) ||
                    !validCost(offer, context)) continue;
            offer.remove("conditions");
            resolved.add(offer);
        }
        return resolved;
    }

    private static ListTag customerRows(ListTag rows, ConditionUtils.Context context) {
        ListTag resolved = new ListTag();
        for (Tag tag : rows) {
            CompoundTag row = (CompoundTag) tag;
            if (!validCost(row, context)) continue;
            ListTag items = row.getList("items", Tag.TAG_COMPOUND);
            ListTag included = new ListTag();
            for (Tag itemTag : items) {
                CompoundTag item = (CompoundTag) itemTag;
                if (!ConditionUtils.matches(item, context) || !itemExists(item, context)) continue;
                item.remove("conditions");
                included.add(item);
            }
            if (items.isEmpty() || !included.isEmpty()) {
                row.put("items", included);
                resolved.add(row);
            }
        }
        return resolved;
    }

    private static boolean validCost(CompoundTag entry, ConditionUtils.Context context) {
        return !entry.contains("cost") || itemExists(entry.getCompound("cost"), context);
    }

    private static boolean itemExists(CompoundTag stack, ConditionUtils.Context context) {
        if (!stack.contains("id", Tag.TAG_STRING)) return false;
        ResourceLocation item = ResourceLocation.tryParse(stack.getString("id"));
        return item != null && context.itemExists().test(item);
    }
}

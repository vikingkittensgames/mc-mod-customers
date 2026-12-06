package com.vikingkittens.mc.customers.common;

import java.util.List;
import java.util.function.Predicate;

import dev.architectury.platform.Platform;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

public final class ConditionUtils {
    private static final String CONDITIONS = "conditions";
    static final Context GAME = new Context(Platform::isModLoaded, item -> BuiltInRegistries.ITEM.containsKey(item));

    record Context(Predicate<String> modLoaded, Predicate<ResourceLocation> itemExists) {}

    private ConditionUtils() {}

    public static boolean matches(CompoundTag entry) {
        return matches(entry, GAME);
    }

    static boolean matches(CompoundTag entry, Context context) {
        return !entry.contains(CONDITIONS) || predicates(entry, CONDITIONS).stream()
                .allMatch(predicate -> predicate.test(context));
    }

    private static List<Predicate<Context>> predicates(CompoundTag entry, String field) {
        if (!(entry.get(field) instanceof ListTag list) ||
                (!list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND)) {
            throw new IllegalArgumentException("Expected a list of conditions in " + field);
        }
        return list.stream().map(tag -> predicate((CompoundTag) tag)).toList();
    }

    private static Predicate<Context> predicate(CompoundTag condition) {
        return switch (condition.getString("type")) {
            case "customers:mod_loaded" -> {
                String modId = requiredString(condition, "modid");
                yield context -> context.modLoaded().test(modId);
            }
            case "customers:item_exists" -> {
                ResourceLocation item = ResourceLocation.parse(requiredString(condition, "item"));
                yield context -> context.itemExists().test(item);
            }
            case "customers:not" -> {
                if (!(condition.get("value") instanceof CompoundTag child)) {
                    throw new IllegalArgumentException("Expected a condition in value");
                }
                yield predicate(child).negate();
            }
            case "customers:or" -> {
                List<Predicate<Context>> children = predicates(condition, "values");
                yield context -> children.stream().anyMatch(child -> child.test(context));
            }
            default -> throw new IllegalArgumentException("Unknown preset condition: " + condition.getString("type"));
        };
    }

    private static String requiredString(CompoundTag condition, String field) {
        if (!condition.contains(field, Tag.TAG_STRING) || condition.getString(field).isEmpty()) {
            throw new IllegalArgumentException("Expected a nonempty string in " + field);
        }
        return condition.getString(field);
    }
}

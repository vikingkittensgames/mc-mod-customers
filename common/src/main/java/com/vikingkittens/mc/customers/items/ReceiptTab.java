package com.vikingkittens.mc.customers.items;

import java.util.Optional;
import java.util.OptionalInt;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

public final class ReceiptTab extends ReceiptFree {
    private static final String TAG_ITEM_ID = "itemID";
    private static final String TAG_COUNT = "count";

    public ReceiptTab(Properties properties) {
        super(properties);
    }

    public static Optional<ResourceLocation> getItemId(ItemStack stack) {
        CompoundTag data = customData(stack);
        return data.contains(TAG_ITEM_ID, Tag.TAG_STRING)
                ? Optional.ofNullable(ResourceLocation.tryParse(data.getString(TAG_ITEM_ID)))
                : Optional.empty();
    }

    public static void setItemId(ItemStack stack, ResourceLocation itemId) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.putString(TAG_ITEM_ID, itemId.toString()));
    }

    public static OptionalInt getCount(ItemStack stack) {
        CompoundTag data = customData(stack);
        return data.contains(TAG_COUNT, Tag.TAG_INT)
                ? OptionalInt.of(data.getInt(TAG_COUNT))
                : OptionalInt.empty();
    }

    public static void setCount(ItemStack stack, int count) {
        if (count <= 0) {
            throw new IllegalArgumentException("Receipt item count must be positive");
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.putInt(TAG_COUNT, count));
    }

    public static ItemStack createItem(ItemStack receipt) {
        Optional<ResourceLocation> itemId = getItemId(receipt);
        OptionalInt count = getCount(receipt);
        if (itemId.isEmpty() || count.isEmpty() || count.getAsInt() <= 0) {
            return ItemStack.EMPTY;
        }
        return BuiltInRegistries.ITEM.getOptional(itemId.get())
                .filter(item -> item != Items.AIR)
                .map(item -> new ItemStack(item, count.getAsInt()))
                .orElse(ItemStack.EMPTY);
    }

    private static CompoundTag customData(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? new CompoundTag() : data.copyTag();
    }
}

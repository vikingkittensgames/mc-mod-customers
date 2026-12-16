package com.vikingkittens.mc.customers.items;

import java.util.Optional;

import dev.architectury.event.EventResult;
import dev.architectury.event.events.common.EntityEvent;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import com.vikingkittens.mc.customers.compatability.LevelCUtils;

public final class ReceiptFree extends Item {
    private static final String TAG_RECEIPT_ID = "receiptID";

    public ReceiptFree(Properties properties) {
        super(properties);
    }

    public static Optional<String> getReceiptId(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.copyTag().contains(TAG_RECEIPT_ID, Tag.TAG_STRING)) {
            return Optional.empty();
        }
        return Optional.of(data.copyTag().getString(TAG_RECEIPT_ID));
    }

    public static void setReceiptId(ItemStack stack, String receiptId) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.putString(TAG_RECEIPT_ID, receiptId));
    }

    static void initialize() {
        EntityEvent.ADD.register(ReceiptFree::onEntityAdded);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (!LevelCUtils.isClientSide(level)) {
            stack.setCount(0);
        }
    }

    static EventResult onEntityAdded(Entity entity, Level level) {
        if (entity instanceof ItemEntity itemEntity && itemEntity.getItem().getItem() instanceof ReceiptFree) {
            return EventResult.interruptFalse();
        }
        return EventResult.pass();
    }
}

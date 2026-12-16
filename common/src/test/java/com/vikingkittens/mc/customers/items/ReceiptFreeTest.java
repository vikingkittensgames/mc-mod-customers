package com.vikingkittens.mc.customers.items;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import com.vikingkittens.mc.customers.MinecraftTestBootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReceiptFreeTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        MinecraftTestBootstrap.bootstrap();
    }

    @Test
    void storesReceiptIdWithoutReplacingOtherCustomData() {
        ItemStack stack = new ItemStack(Items.PAPER);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.putString("other", "kept"));
        assertTrue(ReceiptFree.getReceiptId(stack).isEmpty());

        ReceiptFree.setReceiptId(stack, "first-receipt");

        assertEquals("first-receipt", ReceiptFree.getReceiptId(stack).orElseThrow());
        assertEquals("first-receipt", stack.get(DataComponents.CUSTOM_DATA).copyTag().getString("receiptID"));
        assertEquals("kept", stack.get(DataComponents.CUSTOM_DATA).copyTag().getString("other"));
        assertEquals("first-receipt", ReceiptFree.getReceiptId(stack.copy()).orElseThrow());

        ReceiptFree.setReceiptId(stack, "second-receipt");
        assertEquals("second-receipt", ReceiptFree.getReceiptId(stack).orElseThrow());
    }

    @Test
    void clearsReceiptFromPlayerInventoryOnServerTick() {
        ReceiptFree receipt = mock(ReceiptFree.class, CALLS_REAL_METHODS);
        ItemStack stack = mock(ItemStack.class);

        receipt.inventoryTick(stack, mock(Level.class), mock(Entity.class), 0, false);

        verify(stack).setCount(0);
    }

    @Test
    void preventsReceiptItemEntityFromEnteringWorld() {
        ReceiptFree receipt = mock(ReceiptFree.class);
        ItemStack stack = mock(ItemStack.class);
        ItemEntity entity = mock(ItemEntity.class);
        when(stack.getItem()).thenReturn(receipt);
        when(entity.getItem()).thenReturn(stack);

        assertTrue(ReceiptFree.onEntityAdded(entity, mock(Level.class)).isFalse());
    }

    @Test
    void allowsOtherEntitiesToEnterWorld() {
        assertFalse(ReceiptFree.onEntityAdded(mock(Entity.class), mock(Level.class))
                .interruptsFurtherEvaluation());
    }
}

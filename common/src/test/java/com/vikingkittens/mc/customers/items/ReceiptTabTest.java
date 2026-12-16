package com.vikingkittens.mc.customers.items;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import com.vikingkittens.mc.customers.MinecraftTestBootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReceiptTabTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        MinecraftTestBootstrap.bootstrap();
    }

    @Test
    void storesItemIdentityAndCountAndCreatesItem() {
        ItemStack receipt = new ItemStack(Items.PAPER);
        ReceiptFree.setReceiptId(receipt, "boss-round");
        ResourceLocation apple = ResourceLocation.parse("minecraft:apple");

        ReceiptTab.setItemId(receipt, apple);
        ReceiptTab.setCount(receipt, 3);

        assertEquals(apple, ReceiptTab.getItemId(receipt).orElseThrow());
        assertEquals(3, ReceiptTab.getCount(receipt).orElseThrow());
        assertEquals("minecraft:apple", receipt.get(DataComponents.CUSTOM_DATA).copyTag().getString("itemID"));
        assertEquals(3, receipt.get(DataComponents.CUSTOM_DATA).copyTag().getInt("count"));
        assertEquals("boss-round", ReceiptFree.getReceiptId(receipt).orElseThrow());

        ItemStack payment = ReceiptTab.createItem(receipt);
        assertTrue(payment.is(Items.APPLE));
        assertEquals(3, payment.getCount());
    }

    @Test
    void doesNotCreateAnItemFromMissingOrUnknownData() {
        ItemStack receipt = new ItemStack(Items.PAPER);
        assertTrue(ReceiptTab.createItem(receipt).isEmpty());

        ReceiptTab.setItemId(receipt, ResourceLocation.parse("customers:missing_item"));
        ReceiptTab.setCount(receipt, 1);
        assertTrue(ReceiptTab.createItem(receipt).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> ReceiptTab.setCount(receipt, 0));
    }

    @Test
    void inheritsWorldEntryCleanup() {
        ItemStack stack = mock(ItemStack.class);
        ItemEntity entity = mock(ItemEntity.class);
        when(stack.getItem()).thenReturn(mock(ReceiptTab.class));
        when(entity.getItem()).thenReturn(stack);

        assertTrue(ReceiptFree.onEntityAdded(entity, mock(Level.class)).isFalse());
    }

    @Test
    void inheritsInventoryTickCleanup() {
        ReceiptTab receipt = mock(ReceiptTab.class, CALLS_REAL_METHODS);
        ItemStack stack = mock(ItemStack.class);

        receipt.inventoryTick(stack, mock(Level.class), mock(Entity.class), 0, false);

        verify(stack).setCount(0);
    }
}

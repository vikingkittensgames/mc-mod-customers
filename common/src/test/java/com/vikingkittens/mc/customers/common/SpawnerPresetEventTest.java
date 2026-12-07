package com.vikingkittens.mc.customers.common;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import com.vikingkittens.mc.customers.MinecraftTestBootstrap;
import com.vikingkittens.mc.customers.customer.CustomerEvents;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerBlockEntity;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerMode;
import com.vikingkittens.mc.customers.supplier.SupplierEvents;
import com.vikingkittens.mc.customers.supplier.SupplierSpawnerBlockEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SpawnerPresetEventTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        MinecraftTestBootstrap.bootstrap();
    }

    @Test
    void capturesTheNamespacedPresetIdAtEventCreation() {
        ServerLevel level = mock(ServerLevel.class);
        var customer = mock(CustomerSpawnerBlockEntity.class);
        var supplier = mock(SupplierSpawnerBlockEntity.class);
        BlockPos customerPos = BlockPos.ZERO;
        BlockPos supplierPos = customerPos.east();
        when(level.hasChunkAt(customerPos)).thenReturn(true);
        when(level.hasChunkAt(supplierPos)).thenReturn(true);
        when(level.getBlockEntity(customerPos)).thenReturn(customer);
        when(level.getBlockEntity(supplierPos)).thenReturn(supplier);
        when(customer.getPresetId()).thenReturn(ResourceLocation.parse("customers:cookies_and_milk"));
        when(supplier.getPresetId()).thenReturn(ResourceLocation.parse("example:lumberyard"));

        var customerEvent = new CustomerEvents.CustomerEvent(level, customerPos, CustomerSpawnerMode.DAY);
        var supplierEvent = new SupplierEvents.SupplierEvent(level, supplierPos);
        assertEquals("customers:cookies_and_milk", customerEvent.preset());
        assertEquals("example:lumberyard", supplierEvent.preset());

        when(customer.getPresetId()).thenReturn(null);
        assertNull(new CustomerEvents.CustomerEvent(level, customerPos, CustomerSpawnerMode.DAY).preset());
        assertEquals("customers:cookies_and_milk", customerEvent.preset());
    }

    @Test
    void leavesThePresetUnsetWhenTheSpawnerChunkIsUnloaded() {
        ServerLevel level = mock(ServerLevel.class);
        assertNull(new SupplierEvents.SupplierEvent(level, BlockPos.ZERO).preset());
        verify(level, never()).getBlockEntity(BlockPos.ZERO);
    }
}

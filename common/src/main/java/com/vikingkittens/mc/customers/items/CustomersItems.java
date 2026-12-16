package com.vikingkittens.mc.customers.items;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;

import com.vikingkittens.mc.customers.Customers;

public final class CustomersItems {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Customers.MODID, Registries.ITEM);

    public static final RegistrySupplier<ReceiptFree> RECEIPT_FREE = ITEMS.register(
            "receipt_free", () -> new ReceiptFree(new Item.Properties().stacksTo(1)));
    public static final RegistrySupplier<ReceiptTab> RECEIPT_TAB = ITEMS.register(
            "receipt_tab", () -> new ReceiptTab(new Item.Properties().stacksTo(1)));

    private CustomersItems() {}

    public static void initialize() {
        ITEMS.register();
        ReceiptFree.initialize();
    }
}

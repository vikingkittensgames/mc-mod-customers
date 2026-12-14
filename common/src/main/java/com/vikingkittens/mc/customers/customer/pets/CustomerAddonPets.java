package com.vikingkittens.mc.customers.customer.pets;

import dev.architectury.registry.menu.MenuRegistry;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import com.vikingkittens.mc.customers.Customers;

public final class CustomerAddonPets {
    private static final String ID = "customer_addon_pets";
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Customers.MODID, Registries.BLOCK);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Customers.MODID, Registries.BLOCK_ENTITY_TYPE);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Customers.MODID, Registries.ITEM);

    public static final RegistrySupplier<CustomerAddonPetsBlock> BLOCK = BLOCKS.register(
            ID, () -> new CustomerAddonPetsBlock(BlockBehaviour.Properties.of().strength(2.0F))
    );
    public static final RegistrySupplier<BlockEntityType<CustomerAddonPetsBlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register(ID, () -> BlockEntityType.Builder.of(CustomerAddonPetsBlockEntity::new, BLOCK.get())
                    .build(null));
    public static final RegistrySupplier<BlockItem> ITEM = ITEMS.register(
            ID, () -> new BlockItem(BLOCK.get(), new Item.Properties())
    );

    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Customers.MODID, Registries.MENU);
    public static final RegistrySupplier<MenuType<CustomerAddonPetsMenu>> MENU = MENUS.register(
            ID, () -> MenuRegistry.ofExtended(CustomerAddonPetsMenu::new)
    );

    private CustomerAddonPets() {}

    public static void initialize() {
        BLOCKS.register();
        BLOCK_ENTITIES.register();
        ITEMS.register();
        MENUS.register();
    }
}

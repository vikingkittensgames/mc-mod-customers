package com.vikingkittens.mc.customers.customer.bosses;

import dev.architectury.registry.menu.MenuRegistry;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import com.vikingkittens.mc.customers.Customers;

public final class CustomerAddonBosses {
    private static final String ID = "customer_addon_bosses";
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Customers.MODID, Registries.BLOCK);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Customers.MODID, Registries.BLOCK_ENTITY_TYPE);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Customers.MODID, Registries.ITEM);
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Customers.MODID, Registries.MENU);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Customers.MODID, Registries.SOUND_EVENT);
    public static final ResourceLocation TIMPANI_ID =
            ResourceLocation.fromNamespaceAndPath(Customers.MODID, "timpani");
    public static final RegistrySupplier<SoundEvent> TIMPANI =
            SOUNDS.register("timpani", () -> SoundEvent.createVariableRangeEvent(TIMPANI_ID));

    public static final RegistrySupplier<CustomerAddonBossesBlock> BLOCK = BLOCKS.register(
            ID, () -> new CustomerAddonBossesBlock(BlockBehaviour.Properties.of().strength(2.0F)));
    public static final RegistrySupplier<BlockEntityType<CustomerAddonBossesBlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register(ID, () ->
                    BlockEntityType.Builder.of(CustomerAddonBossesBlockEntity::new, BLOCK.get()).build(null));
    public static final RegistrySupplier<BlockItem> ITEM = ITEMS.register(
            ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    public static final RegistrySupplier<MenuType<CustomerAddonBossesMenu>> MENU = MENUS.register(
            ID, () -> MenuRegistry.ofExtended(CustomerAddonBossesMenu::new));

    private CustomerAddonBosses() {}

    public static void initialize() {
        BLOCKS.register();
        BLOCK_ENTITIES.register();
        ITEMS.register();
        MENUS.register();
        SOUNDS.register();
    }
}

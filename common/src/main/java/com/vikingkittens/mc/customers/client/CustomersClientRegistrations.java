package com.vikingkittens.mc.customers.client;

import java.util.Collection;
import java.util.stream.Stream;

import dev.architectury.event.events.client.ClientPlayerEvent;
import dev.architectury.registry.client.level.entity.EntityModelLayerRegistry;
import dev.architectury.registry.client.level.entity.EntityRendererRegistry;
import dev.architectury.registry.client.rendering.BlockEntityRendererRegistry;
import dev.architectury.registry.client.rendering.RenderTypeRegistry;
import dev.architectury.registry.menu.MenuRegistry;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.world.level.block.Block;

import com.vikingkittens.mc.customers.appearance.monsters.MonsterCustomersVillagerAppearance;
import com.vikingkittens.mc.customers.client.appearance.CustomersVillagerAppearanceEntityRenderer;
import com.vikingkittens.mc.customers.client.appearance.CustomersVillagerClientAppearances;
import com.vikingkittens.mc.customers.client.appearance.monsters.MonsterCustomersVillagerClientAppearance;
import com.vikingkittens.mc.customers.client.appearance.skins.SkinCustomersVillagerClientAppearanceProvider;
import com.vikingkittens.mc.customers.client.customer.CustomerPickupCounterBlockEntityRenderer;
import com.vikingkittens.mc.customers.client.customer.CustomerSpawnerBlockScreen;
import com.vikingkittens.mc.customers.client.customer.CustomerSpawnerIconBlockEntityRenderer;
import com.vikingkittens.mc.customers.client.customer.CustomerSpawnerSnapshotManager;
import com.vikingkittens.mc.customers.client.customer.CustomerVillagerEntityRenderer;
import com.vikingkittens.mc.customers.client.customer.CustomersDisplayCaseBlockEntityRenderer;
import com.vikingkittens.mc.customers.client.customer.CustomersDisplayCaseBlockScreen;
import com.vikingkittens.mc.customers.client.customer.bosses.CustomerAddonBossesScreen;
import com.vikingkittens.mc.customers.client.customer.pets.CustomerAddonPetsScreen;
import com.vikingkittens.mc.customers.client.supplier.SupplierSpawnerBlockScreen;
import com.vikingkittens.mc.customers.client.supplier.SupplierSpawnerIconBlockEntityRenderer;
import com.vikingkittens.mc.customers.customer.Customer;
import com.vikingkittens.mc.customers.customer.CustomerPaymentBox;
import com.vikingkittens.mc.customers.customer.CustomerPickupCounter;
import com.vikingkittens.mc.customers.customer.CustomerSpawner;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerItem;
import com.vikingkittens.mc.customers.customer.CustomersDisplayCase;
import com.vikingkittens.mc.customers.customer.bosses.CustomerAddonBosses;
import com.vikingkittens.mc.customers.customer.pets.CustomerAddonPets;
import com.vikingkittens.mc.customers.supplier.Supplier;
import com.vikingkittens.mc.customers.supplier.SupplierSpawner;
import com.vikingkittens.mc.customers.supplier.SupplierSpawnerItem;

public final class CustomersClientRegistrations {
    private CustomersClientRegistrations() {}

    public static void initialize() {
        initializeRuntime();
        registerScreens();
        registerRenderers();
    }

    public static void initializeRuntime() {
        registerAppearances();
        CustomerSpawnerItem.register();
        SupplierSpawnerItem.register();
        registerRenderTypes(
                CustomerPaymentBox.BLOCKS.values(),
                CustomerPickupCounter.BLOCKS.values()
        );
        ClientPlayerEvent.CLIENT_PLAYER_QUIT.register(player -> CustomerSpawnerSnapshotManager.clear());
    }

    static void registerRenderTypes(
            Collection<? extends java.util.function.Supplier<? extends Block>> paymentBoxes,
            Collection<? extends java.util.function.Supplier<? extends Block>> pickupCounters
    ) {
        Block[] blocks = Stream.of(
                        paymentBoxes,
                        pickupCounters
                )
                .flatMap(Collection::stream)
                .map(java.util.function.Supplier::get)
                .toArray(Block[]::new);
        RenderTypeRegistry.register(RenderType.translucent(), blocks);
    }

    private static void registerAppearances() {
        CustomersVillagerClientAppearances.register(
                MonsterCustomersVillagerAppearance.ID,
                MonsterCustomersVillagerClientAppearance::new
        );
        CustomersVillagerClientAppearances.registerProvider(
                SkinCustomersVillagerClientAppearanceProvider.INSTANCE
        );
    }

    private static void registerScreens() {
        MenuRegistry.registerScreenFactory(CustomerAddonBosses.MENU.get(), CustomerAddonBossesScreen::new);
        MenuRegistry.registerScreenFactory(CustomerAddonPets.MENU.get(), CustomerAddonPetsScreen::new);
        MenuRegistry.registerScreenFactory(
                CustomerSpawner.CUSTOMER_SPAWNER_MENU.get(),
                CustomerSpawnerBlockScreen::new
        );
        MenuRegistry.registerScreenFactory(
                SupplierSpawner.SUPPLIER_SPAWNER_MENU.get(),
                SupplierSpawnerBlockScreen::new
        );
        MenuRegistry.registerScreenFactory(
                CustomersDisplayCase.MENU.get(),
                CustomersDisplayCaseBlockScreen::new
        );
    }

    private static void registerRenderers() {
        BlockEntityRendererRegistry.register(CustomerSpawner.CUSTOMER_SPAWNER_ENTITY.get(),
                CustomerSpawnerIconBlockEntityRenderer::new);
        BlockEntityRendererRegistry.register(SupplierSpawner.SUPPLIER_SPAWNER_ENTITY.get(),
                SupplierSpawnerIconBlockEntityRenderer::new);
        EntityModelLayerRegistry.register(
                CustomerVillagerEntityRenderer.MODEL_LAYER,
                CustomerVillagerEntityRenderer.Model::createBodyLayer
        );
        BlockEntityRendererRegistry.register(
                CustomerPickupCounter.BLOCK_ENTITY.get(),
                CustomerPickupCounterBlockEntityRenderer::new
        );
        BlockEntityRendererRegistry.register(
                CustomersDisplayCase.BLOCK_ENTITY.get(),
                CustomersDisplayCaseBlockEntityRenderer::new
        );
        EntityRendererRegistry.register(Customer.CUSTOMER_SEAT, NoopRenderer::new);
        EntityRendererRegistry.register(
                Customer.CUSTOMER_VILLAGER,
                context -> new CustomersVillagerAppearanceEntityRenderer<>(
                        context,
                        new CustomerVillagerEntityRenderer(context)
                )
        );
        EntityRendererRegistry.register(
                Supplier.SUPPLIER_VILLAGER,
                context -> new CustomersVillagerAppearanceEntityRenderer<>(
                        context,
                        new VillagerRenderer(context)
                )
        );
    }
}

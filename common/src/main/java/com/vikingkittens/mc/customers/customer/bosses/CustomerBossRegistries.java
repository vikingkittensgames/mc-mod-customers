package com.vikingkittens.mc.customers.customer.bosses;

import dev.architectury.registry.registries.Registrar;
import dev.architectury.registry.registries.RegistrarManager;

import net.minecraft.resources.ResourceLocation;

import com.vikingkittens.mc.customers.Customers;

public final class CustomerBossRegistries {
    private static final Registrar<CustomerBossProvider> BOSSES = RegistrarManager.get(Customers.MODID)
            .<CustomerBossProvider>builder(ResourceLocation.fromNamespaceAndPath(Customers.MODID, "customer_boss"))
            .syncToClients()
            .build();

    private CustomerBossRegistries() {}

    public static Registrar<CustomerBossProvider> bosses() {
        return BOSSES;
    }
}

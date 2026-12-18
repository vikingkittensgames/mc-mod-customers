package com.vikingkittens.mc.customers.customer.bosses.rory;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import com.vikingkittens.mc.customers.Customers;
import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;
import com.vikingkittens.mc.customers.customer.bosses.CustomerBoss;
import com.vikingkittens.mc.customers.customer.bosses.CustomerBossProvider;
import com.vikingkittens.mc.customers.customer.bosses.CustomerBossRegistries;

public final class CustomerBossRoryProvider implements CustomerBossProvider {
    public static void initialize() {
        CustomerBossRegistries.bosses().register(
                ResourceLocation.fromNamespaceAndPath(Customers.MODID, "rory"), CustomerBossRoryProvider::new);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("customer_boss.customers.rory");
    }

    @Override
    public CustomerBoss upgradeToBoss(CustomerVillagerEntity customer) {
        return new CustomerBossRory(customer);
    }
}

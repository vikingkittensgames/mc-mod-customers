package com.vikingkittens.mc.customers.customer.bosses.robin;

import net.minecraft.network.chat.Component;

import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;
import com.vikingkittens.mc.customers.customer.bosses.CustomerBoss;
import com.vikingkittens.mc.customers.customer.bosses.CustomerBossProvider;
import com.vikingkittens.mc.customers.customer.bosses.CustomerBossRegistries;

public final class CustomerBossRobinProvider implements CustomerBossProvider {
    public static void initialize() {
        CustomerBossRegistries.bosses().register(CustomerBossRobin.ID, CustomerBossRobinProvider::new);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("customer_boss.customers.robin");
    }

    @Override
    public CustomerBoss upgradeToBoss(CustomerVillagerEntity customer) {
        return new CustomerBossRobin(customer);
    }
}

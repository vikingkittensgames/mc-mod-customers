package com.vikingkittens.mc.customers.customer.bosses.landry;

import net.minecraft.network.chat.Component;

import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;
import com.vikingkittens.mc.customers.customer.bosses.CustomerBoss;
import com.vikingkittens.mc.customers.customer.bosses.CustomerBossProvider;
import com.vikingkittens.mc.customers.customer.bosses.CustomerBossRegistries;

public final class CustomerBossLandryProvider implements CustomerBossProvider {
    public static void initialize() {
        CustomerBossRegistries.bosses().register(CustomerBossLandry.ID, CustomerBossLandryProvider::new);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("customer_boss.customers.landry");
    }

    @Override
    public CustomerBoss upgradeToBoss(CustomerVillagerEntity customer) {
        return new CustomerBossLandry(customer);
    }
}

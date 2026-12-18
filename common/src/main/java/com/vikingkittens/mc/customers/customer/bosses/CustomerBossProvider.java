package com.vikingkittens.mc.customers.customer.bosses;

import net.minecraft.network.chat.Component;

import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;

public interface CustomerBossProvider {
    Component getDisplayName();

    CustomerBoss upgradeToBoss(CustomerVillagerEntity customer);
}

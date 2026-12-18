package com.vikingkittens.mc.customers.customer.bosses;

import net.minecraft.network.chat.Component;

import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;

/** Registered boss type; its display name is used in the future selection list. */
public interface CustomerBossProvider {
    Component getDisplayName();

    CustomerBoss create(CustomerVillagerEntity customer);
}

package com.vikingkittens.mc.customers.customer.bosses.rory;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.VillagerProfession;

import com.vikingkittens.mc.customers.Customers;
import com.vikingkittens.mc.customers.customer.Customer;
import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;
import com.vikingkittens.mc.customers.customer.bosses.CustomerBoss;

public final class CustomerBossRory extends CustomerBoss {
    private static final String PROFESSION_NAME = "customer_boss_rory";
    private static final ResourceKey<VillagerProfession> PROFESSION = ResourceKey.create(
            Registries.VILLAGER_PROFESSION, ResourceLocation.fromNamespaceAndPath(Customers.MODID, PROFESSION_NAME));

    public static void initialize() {
        Customer.registerProfession(PROFESSION_NAME);
    }

    public CustomerBossRory(CustomerVillagerEntity customer) {
        super(customer);
    }

    @Override
    public Component getNameComponent() {
        return Component.translatable("customer_boss.customers.rory.name");
    }

    @Override
    public ResourceKey<VillagerProfession> getProfession() {
        return PROFESSION;
    }
}

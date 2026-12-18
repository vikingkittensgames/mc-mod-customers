package com.vikingkittens.mc.customers.customer.bosses.landry;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.VillagerProfession;

import com.vikingkittens.mc.customers.Customers;
import com.vikingkittens.mc.customers.customer.Customer;
import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;
import com.vikingkittens.mc.customers.customer.bosses.CustomerBoss;

public final class CustomerBossLandry extends CustomerBoss {
    static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Customers.MODID, "customer_boss_landry");
    private static final ResourceKey<VillagerProfession> PROFESSION =
            ResourceKey.create(Registries.VILLAGER_PROFESSION, ID);

    public static void initialize() {
        Customer.registerProfession(ID.getPath());
    }

    public CustomerBossLandry(CustomerVillagerEntity customer) {
        super(customer);
    }

    @Override
    public Component getNameComponent() {
        return Component.translatable("customer_boss.customers.landry.name");
    }

    @Override
    public ResourceKey<VillagerProfession> getProfession() {
        return PROFESSION;
    }
}

package com.vikingkittens.mc.customers.customer.bosses.robin;

import org.junit.jupiter.api.Test;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;

class CustomerBossRobinProviderTest {
    @Test
    void createsRobinWithTheExpectedProfessionAndDistinctTranslatedNames() {
        CustomerBossRobinProvider provider = new CustomerBossRobinProvider();
        CustomerVillagerEntity customer = mock(CustomerVillagerEntity.class);
        CustomerBossRobin boss = assertInstanceOf(CustomerBossRobin.class, provider.upgradeToBoss(customer));

        assertEquals(ResourceLocation.parse("customers:customer_boss_robin"), boss.getProfession().location());
        assertEquals(Component.translatable("customer_boss.customers.robin"), provider.getDisplayName());
        assertEquals(Component.translatable("customer_boss.customers.robin.name"), boss.getNameComponent());
    }
}

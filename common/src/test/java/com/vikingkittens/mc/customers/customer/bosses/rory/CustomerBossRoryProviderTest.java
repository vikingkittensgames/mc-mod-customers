package com.vikingkittens.mc.customers.customer.bosses.rory;

import org.junit.jupiter.api.Test;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;

class CustomerBossRoryProviderTest {
    @Test
    void createsRoryWithTheExpectedProfessionAndDistinctTranslatedNames() {
        CustomerBossRoryProvider provider = new CustomerBossRoryProvider();
        CustomerVillagerEntity customer = mock(CustomerVillagerEntity.class);
        CustomerBossRory boss = assertInstanceOf(CustomerBossRory.class, provider.upgradeToBoss(customer));

        assertEquals(ResourceLocation.parse("customers:customer_boss_rory"), boss.getProfession().location());
        assertEquals(Component.translatable("customer_boss.customers.rory"), provider.getDisplayName());
        assertEquals(Component.translatable("customer_boss.customers.rory.name"), boss.getNameComponent());
    }
}

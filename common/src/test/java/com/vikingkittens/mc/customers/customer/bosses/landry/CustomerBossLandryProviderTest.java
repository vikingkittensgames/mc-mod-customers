package com.vikingkittens.mc.customers.customer.bosses.landry;

import org.junit.jupiter.api.Test;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;

class CustomerBossLandryProviderTest {
    @Test
    void createsLandryWithTheExpectedProfessionAndDistinctTranslatedNames() {
        CustomerBossLandryProvider provider = new CustomerBossLandryProvider();
        CustomerVillagerEntity customer = mock(CustomerVillagerEntity.class);
        CustomerBossLandry boss = assertInstanceOf(CustomerBossLandry.class, provider.upgradeToBoss(customer));

        assertEquals(ResourceLocation.parse("customers:customer_boss_landry"), boss.getProfession().location());
        assertEquals(Component.translatable("customer_boss.customers.landry"), provider.getDisplayName());
        assertEquals(Component.translatable("customer_boss.customers.landry.name"), boss.getNameComponent());
    }
}

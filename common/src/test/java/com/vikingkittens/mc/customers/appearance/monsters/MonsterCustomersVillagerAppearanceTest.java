package com.vikingkittens.mc.customers.appearance.monsters;

import org.junit.jupiter.api.Test;

import net.minecraft.resources.ResourceLocation;

import com.vikingkittens.mc.customers.appearance.CustomersVillager;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MonsterCustomersVillagerAppearanceTest {
    @Test
    void excludesSupplierProfessionAndAllowsAdditionalProfessions() {
        var appearance = new MonsterCustomersVillagerAppearance();
        var villager = mock(CustomersVillager.class);
        when(villager.getProfessionId()).thenReturn(ResourceLocation.fromNamespaceAndPath("customers", "supplier"));
        assertFalse(appearance.isApplicable(villager));

        when(villager.getProfessionId()).thenReturn(ResourceLocation.fromNamespaceAndPath("example", "customer"));
        assertTrue(appearance.isApplicable(villager));
    }
}

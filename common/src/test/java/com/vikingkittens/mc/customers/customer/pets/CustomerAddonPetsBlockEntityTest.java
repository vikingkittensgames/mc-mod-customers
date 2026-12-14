package com.vikingkittens.mc.customers.customer.pets;

import java.util.UUID;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import com.vikingkittens.mc.customers.MinecraftTestBootstrap;
import com.vikingkittens.mc.customers.customer.CustomerEvents.CustomerSpawned;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerBlockEntity;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerLevelSettings;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerMode;
import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;
import com.vikingkittens.mc.customers.customer.pets.CustomerAddonPetsBlockEntity.PetsLevelSettings;

import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CustomerAddonPetsBlockEntityTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        MinecraftTestBootstrap.bootstrap();
    }

    @Test
    void usesAddonSettingsForTheActiveLevelOnlyWhenTheLegacyChanceIsZero() {
        var addon = mock(CustomerAddonPetsBlockEntity.class);
        var spawner = mock(CustomerSpawnerBlockEntity.class);
        var spawnerSettings = mock(CustomerSpawnerLevelSettings.class);
        var addonSettings = new PetsLevelSettings(() -> {});
        var customer = mock(CustomerVillagerEntity.class);
        UUID customerId = UUID.randomUUID();
        when(customer.getUUID()).thenReturn(customerId);
        var event = new CustomerSpawned(mock(ServerLevel.class), BlockPos.ZERO, CustomerSpawnerMode.DAY, customer);
        doCallRealMethod().when(addon).onCustomerEvent(event);
        when(addon.getCustomerSpawner()).thenReturn(spawner);
        when(spawner.getBlockPos()).thenReturn(BlockPos.ZERO);
        when(spawner.getActiveLevel()).thenReturn(2);
        when(spawner.getLevelSettings(2)).thenReturn(spawnerSettings);
        when(spawnerSettings.isAutoCost()).thenReturn(true);
        when(addon.getLevelSettings(2)).thenReturn(addonSettings);

        addon.onCustomerEvent(event);
        addonSettings.setPetPercentage(1.0F);
        when(spawnerSettings.getPetPercentage()).thenReturn(0.1F);
        addon.onCustomerEvent(event);
        verify(spawner, never()).canSpawnPetFor(customerId);

        when(spawnerSettings.getPetPercentage()).thenReturn(0.0F);
        addon.onCustomerEvent(event);
        verify(spawner).canSpawnPetFor(customerId);
    }
}

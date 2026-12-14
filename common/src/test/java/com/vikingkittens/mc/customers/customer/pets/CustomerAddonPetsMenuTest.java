package com.vikingkittens.mc.customers.customer.pets;

import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.vikingkittens.mc.customers.MinecraftTestBootstrap;
import com.vikingkittens.mc.customers.customer.CustomerAddonMenu;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerBlockEntity;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerLevelSettings;
import com.vikingkittens.mc.customers.customer.pets.CustomerAddonPetsBlockEntity.PetsLevelSettings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

class CustomerAddonPetsMenuTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        MinecraftTestBootstrap.bootstrap();
    }

    @Test
    void seedsTheClientMenuBeforeVanillaSlotDataArrives() {
        var addon = mock(CustomerAddonPetsBlockEntity.class);
        var spawner = mock(CustomerSpawnerBlockEntity.class);
        var automatic = mock(CustomerSpawnerLevelSettings.class);
        var settings = new PetsLevelSettings(() -> {});
        settings.setPetPercentage(0.65F);
        when(addon.getActiveLevel()).thenReturn(2);
        when(addon.getLevelSettings(2)).thenReturn(settings);
        when(addon.getCustomerSpawner()).thenReturn(spawner);
        when(spawner.getLevelSettings(2)).thenReturn(automatic);
        when(automatic.isAutoCost()).thenReturn(true);

        var clientMenu = new CustomerAddonPetsMenu(null, 1, new Inventory(mock(Player.class)), null);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            CustomerAddonPetsMenu.writeOpeningData(buffer, addon);
            clientMenu.readOpeningData(buffer);
            assertEquals(2, clientMenu.getSelectedLevel());
            assertFalse(clientMenu.isInventoryNeeded());
            assertEquals(65, clientMenu.getPetPercentage());
            assertFalse(clientMenu.getSlot(38).isActive());
        } finally {
            buffer.release();
        }
    }

    @Test
    void editsTheChosenLevelAndDisablesInventoryWhenThatLevelUsesAutomaticPrices() {
        Player player = mock(Player.class);
        CustomerAddonPetsBlockEntity addon = mock(CustomerAddonPetsBlockEntity.class);
        CustomerSpawnerBlockEntity spawner = mock(CustomerSpawnerBlockEntity.class);
        when(addon.getCustomerSpawner()).thenReturn(spawner);
        when(addon.getActiveLevel()).thenReturn(1);
        PetsLevelSettings[] settings = new PetsLevelSettings[CustomerAddonMenu.LEVEL_COUNT];
        for (int index = 0; index < settings.length; index++) {
            settings[index] = new PetsLevelSettings(() -> {});
            when(addon.getLevelSettings(index)).thenReturn(settings[index]);
        }
        var automatic = mock(CustomerSpawnerLevelSettings.class);
        when(automatic.isAutoCost()).thenReturn(true);
        when(spawner.getLevelSettings(1)).thenReturn(mock(CustomerSpawnerLevelSettings.class));
        when(spawner.getLevelSettings(2)).thenReturn(automatic);
        CustomerAddonPetsMenu menu = spy(new CustomerAddonPetsMenu(null, 1, new Inventory(player), addon));
        doReturn(true).when(menu).stillValid(player);

        assertEquals(1, menu.getSelectedLevel());
        assertTrue(menu.isInventoryNeeded());
        assertTrue(menu.getSlot(0).isActive());
        assertTrue(menu.getSlot(37).isActive());
        menu.getSlot(37).set(new ItemStack(Items.EMERALD, 3));
        assertEquals(3, settings[1].getPetFoodCost().getCount());
        int stale = menu.percentageButton(40);

        assertTrue(menu.clickMenuButton(player, CustomerAddonMenu.NEXT_LEVEL));
        assertEquals(2, menu.getSelectedLevel());
        assertFalse(menu.isInventoryNeeded());
        assertFalse(menu.getSlot(0).isActive());
        assertFalse(menu.getSlot(37).mayPickup(player));
        assertFalse(menu.getSlot(38).mayPlace(new ItemStack(Items.EMERALD)));
        assertFalse(menu.clickMenuButton(player, stale));
        assertTrue(menu.clickMenuButton(player, menu.percentageButton(50)));
        assertEquals(0.5F, settings[2].getPetPercentage());
        assertEquals(0.0F, settings[1].getPetPercentage());

        assertTrue(menu.clickMenuButton(player, CustomerAddonMenu.PREVIOUS_LEVEL));
        assertEquals(3, menu.getSlot(37).getItem().getCount());
        assertTrue(settings[2].getPetFoodCost().isEmpty());
    }
}

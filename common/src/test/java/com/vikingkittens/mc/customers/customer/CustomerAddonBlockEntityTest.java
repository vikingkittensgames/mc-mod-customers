package com.vikingkittens.mc.customers.customer;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import com.vikingkittens.mc.customers.MinecraftTestBootstrap;
import com.vikingkittens.mc.customers.customer.CustomerAddonBlock.Connection;
import com.vikingkittens.mc.customers.customer.pets.CustomerAddonPetsBlockEntity.PetsLevelSettings;
import com.vikingkittens.mc.customers.customer.pets.CustomerPet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CustomerAddonBlockEntityTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        MinecraftTestBootstrap.bootstrap();
    }

    @Test
    void reachesTheSpawnerThroughAnAddonAndRejectsACycle() {
        Level level = mock(Level.class);
        BlockPos start = BlockPos.ZERO;
        BlockPos next = start.east();
        BlockPos target = next.north();
        CustomerAddonBlockEntity<PetsLevelSettings> first = addon(level, start, Connection.EAST);
        CustomerAddonBlockEntity<PetsLevelSettings> second = addon(level, next, Connection.NORTH);
        CustomerSpawnerBlockEntity spawner = mock(CustomerSpawnerBlockEntity.class);
        when(level.hasChunkAt(next)).thenReturn(true);
        when(level.hasChunkAt(target)).thenReturn(true);
        when(level.getBlockEntity(next)).thenReturn(second);
        when(level.getBlockEntity(target)).thenReturn(spawner);

        assertSame(spawner, first.getCustomerSpawner());
        when(spawner.getActiveLevel()).thenReturn(2);
        assertEquals(2, first.getActiveLevel());
        assertSame(first.getLevelSettings(2), first.getActiveLevelSettings());

        when(second.getBlockState().getValue(CustomerAddonBlock.CONNECTION)).thenReturn(Connection.WEST);
        when(level.hasChunkAt(start)).thenReturn(true);
        when(level.getBlockEntity(start)).thenReturn(first);
        assertNull(first.getCustomerSpawner());
        assertEquals(0, first.getActiveLevel());
        assertSame(first.getLevelSettings(0), first.getActiveLevelSettings());
    }

    @Test
    void leavesAnUnloadedNeighborUnqueried() {
        Level level = mock(Level.class);
        CustomerAddonBlockEntity<PetsLevelSettings> addon = addon(level, BlockPos.ZERO, Connection.EAST);

        assertNull(addon.getCustomerSpawner());
        verify(level, never()).getBlockEntity(BlockPos.ZERO.east());
    }

    @Test
    void visitsOnlyLoadedAddonsWhoseConnectionsLeadBackToTheSpawner() {
        Level level = mock(Level.class);
        BlockPos spawner = BlockPos.ZERO;
        BlockPos firstPos = spawner.north();
        BlockPos secondPos = firstPos.east();
        BlockPos unrelatedPos = spawner.west();
        CustomerAddonBlockEntity<PetsLevelSettings> first = addon(level, firstPos, Connection.SOUTH);
        CustomerAddonBlockEntity<PetsLevelSettings> second = addon(level, secondPos, Connection.WEST);
        CustomerAddonBlockEntity<PetsLevelSettings> unrelated = addon(level, unrelatedPos, Connection.WEST);

        when(level.hasChunkAt(firstPos)).thenReturn(true);
        when(level.hasChunkAt(secondPos)).thenReturn(true);
        when(level.hasChunkAt(unrelatedPos)).thenReturn(true);
        when(level.getBlockEntity(firstPos)).thenReturn(first);
        when(level.getBlockEntity(secondPos)).thenReturn(second);
        when(level.getBlockEntity(unrelatedPos)).thenReturn(unrelated);

        List<CustomerAddonBlockEntity<?>> connected = new ArrayList<>();
        CustomerAddonBlockEntity.forEachConnectedAddon(level, spawner, connected::add);

        assertEquals(List.of(first, second), connected);
        verify(level, never()).getBlockEntity(spawner.south());
        verify(level, never()).getBlockEntity(unrelatedPos.west());
    }

    @Test
    void publishesToArchitecturyAndDeliversTheSameEventToConnectedAddons() {
        ServerLevel level = mock(ServerLevel.class);
        BlockPos spawnerPos = BlockPos.ZERO;
        BlockPos addonPos = spawnerPos.north();
        CustomerAddonBlockEntity<PetsLevelSettings> addon = spy(addon(level, addonPos, Connection.SOUTH));
        when(level.hasChunkAt(addonPos)).thenReturn(true);
        when(level.getBlockEntity(addonPos)).thenReturn(addon);
        BlockEntityType<?> spawnerType = mock(BlockEntityType.class);
        BlockState spawnerState = mock(BlockState.class);
        when(spawnerType.isValid(spawnerState)).thenReturn(true);
        CustomerSpawnerBlockEntity spawner = new CustomerSpawnerBlockEntity(spawnerType, spawnerPos, spawnerState);
        spawner.setLevel(level);
        var event = new CustomerEvents.CustomerSpawned(
                level, spawnerPos, CustomerSpawnerMode.DAY, mock(CustomerVillagerEntity.class));
        AtomicReference<CustomerEvents.CustomerSpawned> received = new AtomicReference<>();
        Consumer<CustomerEvents.CustomerSpawned> listener = received::set;
        CustomerEvents.CUSTOMER_SPAWNED.register(listener);
        try {
            spawner.publishEvent(event);
            assertSame(event, received.get());
            verify(addon).onCustomerEvent(event);
        } finally {
            CustomerEvents.CUSTOMER_SPAWNED.unregister(listener);
        }
    }

    @Test
    void savesAndLoadsIndependentPetSettingsForEachLevel() {
        Level level = mock(Level.class);
        var addon = addon(level, BlockPos.ZERO, Connection.NONE);
        List<String> availablePets = List.of("minecraft:cat");
        CustomerPet.PetType cat = new CustomerPet.PetType(
                "minecraft:cat",
                Component.literal("Cat"),
                List.of(new ItemStack(Items.COD), new ItemStack(Items.SALMON))
        );
        PetsLevelSettings settings = addon.getLevelSettings(2);
        settings.setPetPercentage(0.5F);
        settings.setPetTypesEnabled(availablePets, false);
        settings.cyclePetFood(cat);
        settings.setPetFoodCost(new ItemStack(Items.EMERALD, 3));

        CompoundTag tag = new CompoundTag();
        addon.saveAdditional(tag, RegistryAccess.EMPTY);
        var restored = addon(level, BlockPos.ZERO, Connection.NONE);
        restored.loadAdditional(tag, RegistryAccess.EMPTY);

        PetsLevelSettings first = restored.getLevelSettings(0);
        assertEquals(0.0F, first.getPetPercentage());
        assertEquals(availablePets, first.getEnabledPetTypes(availablePets));
        assertTrue(first.getPetFoodCost().isEmpty());

        PetsLevelSettings third = restored.getLevelSettings(2);
        assertEquals(0.5F, third.getPetPercentage());
        assertTrue(third.getEnabledPetTypes(availablePets).isEmpty());
        assertEquals(Items.SALMON, third.getPetFood(cat).getItem());
        assertEquals(Items.EMERALD, third.getPetFoodCost().getItem());
        assertEquals(3, third.getPetFoodCost().getCount());
    }

    private static CustomerAddonBlockEntity<PetsLevelSettings> addon(Level level, BlockPos pos, Connection connection) {
        BlockEntityType<?> type = mock(BlockEntityType.class);
        BlockState state = mock(BlockState.class);
        when(type.isValid(state)).thenReturn(true);
        when(state.hasProperty(CustomerAddonBlock.CONNECTION)).thenReturn(true);
        when(state.getValue(CustomerAddonBlock.CONNECTION)).thenReturn(connection);
        var addon = new CustomerAddonBlockEntity<PetsLevelSettings>(type, pos, state) {
            @Override
            protected PetsLevelSettings createLevelSettings() {
                return new PetsLevelSettings(this::setChanged);
            }
        };
        addon.setLevel(level);
        return addon;
    }
}

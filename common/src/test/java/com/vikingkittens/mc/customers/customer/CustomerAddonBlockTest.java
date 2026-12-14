package com.vikingkittens.mc.customers.customer;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import com.vikingkittens.mc.customers.MinecraftTestBootstrap;
import com.vikingkittens.mc.customers.customer.CustomerAddonBlock.Connection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CustomerAddonBlockTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        MinecraftTestBootstrap.bootstrap();
    }

    @Test
    void keepsAValidConnectionAndChoosesAnotherWhenItIsLost() {
        BlockPos pos = BlockPos.ZERO;
        Map<BlockPos, BlockState> neighbors = new HashMap<>();
        BlockState spawner = spawnerState();
        neighbors.put(pos.north(), spawner);
        neighbors.put(pos.east(), addonState(Connection.EAST));
        neighbors.put(pos.east(2), spawner);

        assertEquals(Connection.EAST, CustomerAddonBlock.selectConnection(pos, Connection.EAST, neighbors::get));
        neighbors.put(pos.east(2), mock(BlockState.class));
        assertEquals(Connection.NORTH, CustomerAddonBlock.selectConnection(pos, Connection.EAST, neighbors::get));
    }

    @Test
    void followsChainsButRejectsCyclesAndDeadEnds() {
        BlockPos pos = BlockPos.ZERO;
        Map<BlockPos, BlockState> neighbors = new HashMap<>();
        neighbors.put(pos.east(), addonState(Connection.NORTH));
        neighbors.put(pos.east().north(), addonState(Connection.WEST));
        neighbors.put(pos.north(), addonState(Connection.SOUTH));

        assertEquals(Connection.NONE, CustomerAddonBlock.selectConnection(pos, Connection.NONE, neighbors::get));
        neighbors.put(pos.north(), addonState(Connection.NONE));
        assertEquals(Connection.NONE, CustomerAddonBlock.selectConnection(pos, Connection.NONE, neighbors::get));
        neighbors.put(pos.north(), spawnerState());
        assertEquals(Connection.EAST, CustomerAddonBlock.selectConnection(pos, Connection.EAST, neighbors::get));
    }

    @Test
    void retainsAnExistingConnectionAcrossAnUnloadedChunk() {
        assertEquals(Connection.NORTH, CustomerAddonBlock.selectConnection(BlockPos.ZERO, Connection.NORTH, pos -> null));
        assertEquals(Connection.NONE, CustomerAddonBlock.selectConnection(BlockPos.ZERO, Connection.NONE, pos -> null));
    }

    private static BlockState spawnerState() {
        BlockState state = mock(BlockState.class);
        when(state.getBlock()).thenReturn(mock(CustomerSpawnerBlock.class));
        return state;
    }

    private static BlockState addonState(Connection connection) {
        BlockState state = mock(BlockState.class);
        when(state.getBlock()).thenReturn(mock(CustomerAddonBlock.class));
        when(state.getValue(CustomerAddonBlock.CONNECTION)).thenReturn(connection);
        return state;
    }
}

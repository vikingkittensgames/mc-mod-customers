package com.vikingkittens.mc.customers.customer;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

import com.vikingkittens.mc.customers.MinecraftTestBootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CustomerSpawnerBlockTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        MinecraftTestBootstrap.bootstrap();
    }

    @Test
    void comparatorReportsWhetherTheSpawnerShouldBeSpawning() {
        CustomerSpawnerBlock block = mock(CustomerSpawnerBlock.class, CALLS_REAL_METHODS);
        BlockState state = mock(BlockState.class);
        Level level = mock(Level.class);
        CustomerSpawnerBlockEntity spawner = mock(CustomerSpawnerBlockEntity.class);

        assertTrue(block.hasAnalogOutputSignal(state));
        assertEquals(0, block.getAnalogOutputSignal(state, level, BlockPos.ZERO));

        when(level.getBlockEntity(BlockPos.ZERO)).thenReturn(spawner);
        when(spawner.shouldBeSpawning()).thenReturn(true, false);
        assertEquals(15, block.getAnalogOutputSignal(state, level, BlockPos.ZERO));
        assertEquals(0, block.getAnalogOutputSignal(state, level, BlockPos.ZERO));
    }

    @Test
    void hasLogBreakingStrength() {
        BlockBehaviour.Properties properties =
                mock(BlockBehaviour.Properties.class);
        when(properties.strength(2.0F)).thenReturn(properties);

        BlockBehaviour.Properties result =
                CustomerSpawnerBlock.withLogStrength(properties);

        assertSame(properties, result);
        verify(properties).strength(2.0F);
    }
}

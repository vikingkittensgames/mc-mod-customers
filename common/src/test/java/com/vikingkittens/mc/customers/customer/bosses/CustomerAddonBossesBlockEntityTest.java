package com.vikingkittens.mc.customers.customer.bosses;

import java.util.ArrayDeque;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.vikingkittens.mc.customers.MinecraftTestBootstrap;
import com.vikingkittens.mc.customers.compatability.persistence.PersistenceCUtils;
import com.vikingkittens.mc.customers.customer.CustomerEvents.CustomerSpawned;
import com.vikingkittens.mc.customers.customer.CustomerEvents.SpawningStopped;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerBlockEntity;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerMode;
import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;
import com.vikingkittens.mc.customers.customer.bosses.CustomerAddonBossesBlockEntity.BossesLevelSettings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class CustomerAddonBossesBlockEntityTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        MinecraftTestBootstrap.bootstrap();
    }

    @Test
    void clearsPendingBossSpawnsWhenSpawningStops() throws ReflectiveOperationException {
        var addon = mock(CustomerAddonBossesBlockEntity.class);
        var pending = new ArrayDeque<>(List.of(0.25F, 0.75F));
        var queueField = CustomerAddonBossesBlockEntity.class.getDeclaredField("bossSpawnAtPercentages");
        queueField.setAccessible(true);
        queueField.set(addon, pending);

        var event = new SpawningStopped(mock(ServerLevel.class), BlockPos.ZERO, CustomerSpawnerMode.DAY);
        doCallRealMethod().when(addon).onCustomerEvent(event);
        addon.onCustomerEvent(event);

        assertTrue(pending.isEmpty());
    }

    @Test
    void upgradesOneCustomerPerSpawnUsingAnAvailableProvider() throws ReflectiveOperationException {
        var addon = mock(CustomerAddonBossesBlockEntity.class);
        var spawner = mock(CustomerSpawnerBlockEntity.class);
        var level = mock(ServerLevel.class);
        var firstCustomer = mock(CustomerVillagerEntity.class);
        var secondCustomer = mock(CustomerVillagerEntity.class);
        var provider = mock(CustomerBossProvider.class);
        var firstBoss = mock(CustomerBoss.class);
        var secondBoss = mock(CustomerBoss.class);
        var settings = new BossesLevelSettings(() -> {});
        var landry = ResourceLocation.parse("customers:customer_boss_landry");
        settings.setNumBossesPerShift(2);
        settings.setBossType(0, ResourceLocation.parse("example:unavailable_boss"));
        settings.setBossType(1, landry);

        var pending = new ArrayDeque<>(List.of(0.4F, 0.6F));
        var queueField = CustomerAddonBossesBlockEntity.class.getDeclaredField("bossSpawnAtPercentages");
        queueField.setAccessible(true);
        queueField.set(addon, pending);

        when(addon.getCustomerSpawner()).thenReturn(spawner);
        when(addon.getLevelSettings(0)).thenReturn(settings);
        when(addon.resolveBossProvider(landry)).thenReturn(provider);
        when(spawner.getBlockPos()).thenReturn(BlockPos.ZERO);
        when(spawner.getProgress()).thenReturn(0.8F);
        when(level.getRandom()).thenReturn(RandomSource.create(1L));
        when(provider.upgradeToBoss(firstCustomer)).thenReturn(firstBoss);
        when(provider.upgradeToBoss(secondCustomer)).thenReturn(secondBoss);

        var firstSpawn = new CustomerSpawned(level, BlockPos.ZERO, CustomerSpawnerMode.DAY, firstCustomer);
        var secondSpawn = new CustomerSpawned(level, BlockPos.ZERO, CustomerSpawnerMode.DAY, secondCustomer);
        doCallRealMethod().when(addon).onCustomerEvent(firstSpawn);
        doCallRealMethod().when(addon).onCustomerEvent(secondSpawn);

        addon.onCustomerEvent(firstSpawn);

        verify(provider).upgradeToBoss(firstCustomer);
        verify(firstBoss).apply();
        verify(spawner).sendPlayersTitle(Component.translatable("messages.customers.boss_incoming")
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        verify(spawner).sendPlayersSound(CustomerAddonBosses.TIMPANI_ID);
        verifyNoMoreInteractions(provider);
        assertEquals(List.of(0.6F), List.copyOf(pending));

        addon.onCustomerEvent(secondSpawn);
        addon.onCustomerEvent(secondSpawn);

        verify(provider).upgradeToBoss(secondCustomer);
        verify(secondBoss).apply();
        verify(spawner, times(2)).sendPlayersTitle(Component.translatable("messages.customers.boss_incoming")
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        verify(spawner, times(2)).sendPlayersSound(CustomerAddonBosses.TIMPANI_ID);
        verifyNoMoreInteractions(provider);
        assertTrue(pending.isEmpty());
    }

    @Test
    void persistsSparseRowsAndTheirBonusItems() {
        var settings = new BossesLevelSettings(() -> {});
        var landry = ResourceLocation.parse("customers:customer_boss_landry");
        settings.setNumBossesPerShift(100);
        settings.setBossType(4, landry);
        settings.bonusInventory().setItem(4, new ItemStack(Items.EMERALD, 3));
        settings.bonusInventory().setItem(1, new ItemStack(Items.APPLE));

        var tag = new CompoundTag();
        settings.write(PersistenceCUtils.writer(tag, RegistryAccess.EMPTY));
        var restored = new BossesLevelSettings(() -> {});
        restored.read(PersistenceCUtils.reader(tag, RegistryAccess.EMPTY));

        assertEquals(99, restored.getNumBossesPerShift());
        assertNull(restored.getBossType(1));
        assertTrue(restored.bonusInventory().getItem(1).is(Items.APPLE));
        assertEquals(landry, restored.getBossType(4));
        assertEquals(1, restored.getEnabledBossTypes().size());
        var enabled = restored.getEnabledBossTypes().getFirst();
        assertEquals(landry, enabled.bossTypeId());
        assertTrue(enabled.bonusItem().is(Items.EMERALD));
        assertEquals(3, enabled.bonusItem().getCount());

        restored.setBossType(4, null);
        restored.setNumBossesPerShift(-1);
        assertTrue(restored.getEnabledBossTypes().isEmpty());
        assertEquals(3, restored.bonusInventory().getItem(4).getCount());
        assertEquals(0, restored.getNumBossesPerShift());
    }
}

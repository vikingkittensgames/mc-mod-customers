package com.vikingkittens.mc.customers.customer.bosses;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.vikingkittens.mc.customers.MinecraftTestBootstrap;
import com.vikingkittens.mc.customers.compatability.persistence.PersistenceCUtils;
import com.vikingkittens.mc.customers.customer.bosses.CustomerAddonBossesBlockEntity.BossesLevelSettings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CustomerAddonBossesBlockEntityTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        MinecraftTestBootstrap.bootstrap();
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

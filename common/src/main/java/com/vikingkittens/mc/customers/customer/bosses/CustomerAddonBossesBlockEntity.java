package com.vikingkittens.mc.customers.customer.bosses;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import dev.architectury.registry.menu.ExtendedMenuProvider;
import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import com.vikingkittens.mc.customers.compatability.persistence.DataReader;
import com.vikingkittens.mc.customers.compatability.persistence.DataWriter;
import com.vikingkittens.mc.customers.compatability.persistence.PersistedContainer;
import com.vikingkittens.mc.customers.customer.CustomerAddonBlockEntity;
import com.vikingkittens.mc.customers.customer.CustomerAddonMenu;
import com.vikingkittens.mc.customers.customer.CustomerEvents;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerBlockEntity;

public final class CustomerAddonBossesBlockEntity
        extends CustomerAddonBlockEntity<CustomerAddonBossesBlockEntity.BossesLevelSettings>
        implements ExtendedMenuProvider {
    public static final int BOSS_ROWS = 5;
    public static final int MAX_BOSSES_PER_SHIFT = 99;

    public CustomerAddonBossesBlockEntity(BlockPos pos, BlockState state) {
        super(CustomerAddonBosses.BLOCK_ENTITY.get(), pos, state);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("screen.customers.customer_addon_bosses");
    }

    @Override
    public CustomerAddonBossesMenu createMenu(int id, Inventory inventory, Player player) {
        return new CustomerAddonBossesMenu(CustomerAddonBosses.MENU.get(), id, inventory, this);
    }

    @Override
    public void saveExtraData(FriendlyByteBuf buffer) {
        CustomerAddonBossesMenu.writeOpeningData(buffer, this);
    }

    @Override
    protected BossesLevelSettings createLevelSettings() {
        return new BossesLevelSettings(this::setChanged);
    }

    void dropBonuses(Level level, BlockPos pos) {
        for (int index = 0; index < CustomerAddonMenu.LEVEL_COUNT; index++) {
            Containers.dropContents(level, pos, getLevelSettings(index).bonusInventory());
        }
    }

    @Override
    public void onCustomerEvent(CustomerEvents.CustomerEvent event) {
        if (event instanceof CustomerEvents.CustomerSpawned spawned) {
            onCustomerSpawned(spawned);
        }
    }

    private void onCustomerSpawned(CustomerEvents.CustomerSpawned event) {
        CustomerSpawnerBlockEntity spawner = getCustomerSpawner();
        if (spawner == null || !spawner.getBlockPos().equals(event.spawnerPosition())) {
            return;
        }
        int level = spawner.getActiveLevel();
        spawner.getLevelSettings(level);
        getLevelSettings(level);
    }

    public record EnabledBossType(ResourceLocation bossTypeId, ItemStack bonusItem) {}

    public static final class BossesLevelSettings extends LevelSettings {
        private static final String TAG_COUNT = "numBossesPerShift";
        private static final String TAG_TYPES = "bossTypes";
        private static final String TAG_BONUSES = "bonusItems";

        private final Runnable changeListener;
        private final PersistedContainer bonuses;
        private final ResourceLocation[] bossTypes = new ResourceLocation[BOSS_ROWS];
        private int numBossesPerShift;

        BossesLevelSettings(Runnable changeListener) {
            this.changeListener = changeListener;
            bonuses = new PersistedContainer(BOSS_ROWS, changeListener);
        }

        public int getNumBossesPerShift() {
            return numBossesPerShift;
        }

        public void setNumBossesPerShift(int value) {
            int count = Mth.clamp(value, 0, MAX_BOSSES_PER_SHIFT);
            if (numBossesPerShift != count) {
                numBossesPerShift = count;
                changeListener.run();
            }
        }

        public @Nullable ResourceLocation getBossType(int row) {
            return bossTypes[row];
        }

        public void setBossType(int row, @Nullable ResourceLocation id) {
            if (!Objects.equals(bossTypes[row], id)) {
                bossTypes[row] = id;
                changeListener.run();
            }
        }

        Container bonusInventory() {
            return bonuses;
        }

        public List<EnabledBossType> getEnabledBossTypes() {
            List<EnabledBossType> enabled = new ArrayList<>();
            for (int row = 0; row < BOSS_ROWS; row++) {
                if (bossTypes[row] != null) {
                    enabled.add(new EnabledBossType(bossTypes[row], bonuses.getItem(row).copy()));
                }
            }
            return List.copyOf(enabled);
        }

        @Override
        protected void read(DataReader input) {
            numBossesPerShift = Mth.clamp(input.getInt(TAG_COUNT).orElse(0), 0, MAX_BOSSES_PER_SHIFT);
            List<String> types = input.getStrings(TAG_TYPES);
            List<ItemStack> storedBonuses = input.getItemStacks(TAG_BONUSES, BOSS_ROWS);
            for (int row = 0; row < BOSS_ROWS; row++) {
                bossTypes[row] = row < types.size() && !types.get(row).isEmpty()
                        ? ResourceLocation.tryParse(types.get(row)) : null;
                bonuses.setItem(row, row < storedBonuses.size() ? storedBonuses.get(row) : ItemStack.EMPTY);
            }
        }

        @Override
        protected void write(DataWriter output) {
            List<String> types = new ArrayList<>(BOSS_ROWS);
            List<ItemStack> storedBonuses = new ArrayList<>(BOSS_ROWS);
            for (int row = 0; row < BOSS_ROWS; row++) {
                types.add(bossTypes[row] == null ? "" : bossTypes[row].toString());
                storedBonuses.add(bonuses.getItem(row));
            }
            output.putInt(TAG_COUNT, numBossesPerShift);
            output.putStrings(TAG_TYPES, types);
            output.putItemStacks(TAG_BONUSES, storedBonuses);
        }
    }
}

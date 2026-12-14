package com.vikingkittens.mc.customers.customer;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import com.vikingkittens.mc.customers.compatability.persistence.DataReader;
import com.vikingkittens.mc.customers.compatability.persistence.DataWriter;
import com.vikingkittens.mc.customers.compatability.persistence.PersistenceCUtils;

public abstract class CustomerAddonBlockEntity<S extends CustomerAddonBlockEntity.LevelSettings> extends BlockEntity {
    private static final String TAG_LEVEL_SETTINGS = "levelSettings";

    private final List<S> levelSettings = new ArrayList<>();

    protected CustomerAddonBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public int getActiveLevel() {
        CustomerSpawnerBlockEntity spawner = getCustomerSpawner();
        return spawner == null ? 0 : spawner.getActiveLevel();
    }

    public S getActiveLevelSettings() {
        return getLevelSettings(getActiveLevel());
    }

    public S getLevelSettings(int levelIndex) {
        if (levelIndex < 0 || levelIndex >= CustomerSpawnerBlockEntity.MAX_LEVELS) {
            throw new IllegalArgumentException("Customer addon level index must be between 0 and 7");
        }
        while (levelSettings.size() <= levelIndex) {
            levelSettings.add(createLevelSettings());
        }
        return levelSettings.get(levelIndex);
    }

    protected abstract S createLevelSettings();

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        DataWriter output = PersistenceCUtils.writer(tag, registries);
        for (S settings : levelSettings) {
            settings.write(output.addChild(TAG_LEVEL_SETTINGS));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        levelSettings.clear();
        PersistenceCUtils.reader(tag, registries).getChildren(TAG_LEVEL_SETTINGS).stream()
                .limit(CustomerSpawnerBlockEntity.MAX_LEVELS)
                .forEach(input -> {
                    S settings = createLevelSettings();
                    settings.read(input);
                    levelSettings.add(settings);
                });
    }

    public abstract static class LevelSettings {
        protected abstract void read(DataReader input);

        protected abstract void write(DataWriter output);
    }

    public void onCustomerEvent(CustomerEvents.CustomerEvent event) {}

    protected static void forEachConnectedAddon(
            Level level, BlockPos spawner, Consumer<CustomerAddonBlockEntity<?>> visit
    ) {
        Set<BlockPos> visited = new HashSet<>();
        Deque<BlockPos> pending = new ArrayDeque<>();
        visited.add(spawner);
        pending.add(spawner);
        while (!pending.isEmpty()) {
            BlockPos parent = pending.removeFirst();
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos pos = parent.relative(direction);
                if (visited.contains(pos) || !level.hasChunkAt(pos)) {
                    continue;
                }
                if (level.getBlockEntity(pos) instanceof CustomerAddonBlockEntity<?> addon &&
                        addon.getConnectionDirection() == direction.getOpposite()) {
                    visited.add(pos);
                    pending.addLast(pos);
                    visit.accept(addon);
                }
            }
        }
    }

    private @Nullable Direction getConnectionDirection() {
        BlockState state = getBlockState();
        return state.hasProperty(CustomerAddonBlock.CONNECTION)
                ? state.getValue(CustomerAddonBlock.CONNECTION).direction() : null;
    }

    /** Returns the spawner at the end of the loaded addon chain, or null if the chain cannot reach one. */
    public @Nullable CustomerSpawnerBlockEntity getCustomerSpawner() {
        Set<BlockPos> visited = new HashSet<>();
        BlockEntity current = this;
        while (current instanceof CustomerAddonBlockEntity<?> addon && visited.add(addon.getBlockPos())) {
            Level level = addon.getLevel();
            Direction direction = addon.getConnectionDirection();
            if (level == null || direction == null) {
                return null;
            }
            BlockPos next = addon.getBlockPos().relative(direction);
            if (!level.hasChunkAt(next)) {
                return null;
            }
            current = level.getBlockEntity(next);
        }
        return current instanceof CustomerSpawnerBlockEntity spawner ? spawner : null;
    }
}

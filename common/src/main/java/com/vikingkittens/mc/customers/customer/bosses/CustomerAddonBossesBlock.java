package com.vikingkittens.mc.customers.customer.bosses;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import com.vikingkittens.mc.customers.compatability.LevelCUtils;
import com.vikingkittens.mc.customers.customer.CustomerAddonBlock;

public final class CustomerAddonBossesBlock extends CustomerAddonBlock {
    private static final MapCodec<CustomerAddonBossesBlock> CODEC = simpleCodec(CustomerAddonBossesBlock::new);

    public CustomerAddonBossesBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!LevelCUtils.isClientSide(level) && !state.is(newState.getBlock()) &&
                level.getBlockEntity(pos) instanceof CustomerAddonBossesBlockEntity addon) {
            addon.dropBonuses(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected MapCodec<CustomerAddonBossesBlock> codec() {
        return CODEC;
    }

    @Override
    public CustomerAddonBossesBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CustomerAddonBossesBlockEntity(pos, state);
    }
}

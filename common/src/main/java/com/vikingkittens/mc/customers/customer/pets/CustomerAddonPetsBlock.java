package com.vikingkittens.mc.customers.customer.pets;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import com.vikingkittens.mc.customers.compatability.LevelCUtils;
import com.vikingkittens.mc.customers.customer.CustomerAddonBlock;

public final class CustomerAddonPetsBlock extends CustomerAddonBlock {
    private static final MapCodec<CustomerAddonPetsBlock> CODEC = simpleCodec(CustomerAddonPetsBlock::new);

    public CustomerAddonPetsBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!LevelCUtils.isClientSide(level) && !state.is(newState.getBlock()) &&
                level.getBlockEntity(pos) instanceof CustomerAddonPetsBlockEntity addon) {
            addon.dropPayments(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected MapCodec<CustomerAddonPetsBlock> codec() {
        return CODEC;
    }

    @Override
    public CustomerAddonPetsBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CustomerAddonPetsBlockEntity(pos, state);
    }
}

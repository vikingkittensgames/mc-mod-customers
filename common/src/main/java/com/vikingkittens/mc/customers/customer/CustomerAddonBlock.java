package com.vikingkittens.mc.customers.customer;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;

import dev.architectury.registry.menu.ExtendedMenuProvider;
import dev.architectury.registry.menu.MenuRegistry;
import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

public abstract class CustomerAddonBlock extends BaseEntityBlock {
    public static final EnumProperty<Connection> CONNECTION = EnumProperty.create("connection", Connection.class);

    private static final Connection[] HORIZONTAL_CONNECTIONS = {
            Connection.NORTH, Connection.SOUTH, Connection.EAST, Connection.WEST
    };

    protected CustomerAddonBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(CONNECTION, Connection.NONE));
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult
    ) {
        if (!(level.getBlockEntity(pos) instanceof MenuProvider provider)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if (provider instanceof ExtendedMenuProvider extended) {
                MenuRegistry.openExtendedMenu(serverPlayer, extended);
            } else {
                serverPlayer.openMenu(provider);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CONNECTION);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Connection connection = selectConnection(context.getClickedPos(), Connection.NONE,
                pos -> getLoadedState(context.getLevel(), pos));
        return defaultBlockState().setValue(CONNECTION, connection);
    }

    @Override
    protected BlockState updateShape(
            BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos
    ) {
        if (!direction.getAxis().isHorizontal()) {
            return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
        }
        Connection current = state.getValue(CONNECTION);
        if (current != Connection.NONE && current.direction() != direction) {
            return state;
        }
        Connection connection = selectConnection(pos, current,
                target -> target.equals(neighborPos) ? neighborState : getLoadedState(level, target));
        return state.setValue(CONNECTION, connection);
    }

    private static @Nullable BlockState getLoadedState(LevelReader level, BlockPos pos) {
        return level.hasChunkAt(pos) ? level.getBlockState(pos) : null;
    }

    static Connection selectConnection(BlockPos pos, Connection current, Function<BlockPos, BlockState> getState) {
        if (current != Connection.NONE && routeToSpawner(pos, current, getState) != Route.DISCONNECTED) {
            return current;
        }
        for (Connection candidate : HORIZONTAL_CONNECTIONS) {
            if (candidate != current && routeToSpawner(pos, candidate, getState) == Route.CONNECTED) {
                return candidate;
            }
        }
        return Connection.NONE;
    }

    private static Route routeToSpawner(BlockPos origin, Connection connection, Function<BlockPos, BlockState> getState) {
        Set<BlockPos> visited = new HashSet<>();
        visited.add(origin);
        BlockPos pos = origin.relative(connection.direction());
        while (visited.add(pos)) {
            BlockState state = getState.apply(pos);
            if (state == null) {
                return Route.UNLOADED;
            }
            if (state.getBlock() instanceof CustomerSpawnerBlock) {
                return Route.CONNECTED;
            }
            if (!(state.getBlock() instanceof CustomerAddonBlock)) {
                break;
            }
            Connection next = state.getValue(CONNECTION);
            if (next == Connection.NONE) {
                break;
            }
            pos = pos.relative(next.direction());
        }
        return Route.DISCONNECTED;
    }

    public enum Connection implements StringRepresentable {
        NONE("none", null),
        NORTH("north", Direction.NORTH),
        SOUTH("south", Direction.SOUTH),
        EAST("east", Direction.EAST),
        WEST("west", Direction.WEST);

        private final String name;
        private final @Nullable Direction direction;

        Connection(String name, @Nullable Direction direction) {
            this.name = name;
            this.direction = direction;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        public @Nullable Direction direction() {
            return direction;
        }
    }

    private enum Route {
        CONNECTED,
        DISCONNECTED,
        UNLOADED
    }
}

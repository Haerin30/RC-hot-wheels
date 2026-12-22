package com.rchotwheels.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class RcStallBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<RcStallBlock> CODEC = simpleCodec(RcStallBlock::new);

    private static final VoxelShape BASE_COUNTER = Block.box(0.0, 0.0, 0.0, 16.0, 12.0, 16.0);
    private static final VoxelShape SHAPE_NORTH = Shapes.or(BASE_COUNTER, Block.box(1.0, 12.0, 12.0, 15.0, 16.0, 15.0));
    private static final VoxelShape SHAPE_SOUTH = Shapes.or(BASE_COUNTER, Block.box(1.0, 12.0, 1.0, 15.0, 16.0, 4.0));
    private static final VoxelShape SHAPE_WEST = Shapes.or(BASE_COUNTER, Block.box(12.0, 12.0, 1.0, 15.0, 16.0, 15.0));
    private static final VoxelShape SHAPE_EAST = Shapes.or(BASE_COUNTER, Block.box(1.0, 12.0, 1.0, 4.0, 16.0, 15.0));

    public RcStallBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SHAPE_SOUTH;
            case WEST -> SHAPE_WEST;
            case EAST -> SHAPE_EAST;
            default -> SHAPE_NORTH;
        };
    }
}

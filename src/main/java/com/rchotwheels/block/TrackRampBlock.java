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

/**
 * Hot Wheels Stunt Launch Ramp!
 * Ascends cleanly toward its FACING direction in 4-pixel smooth steps (easily climbed by RC cars)
 * and launches fast-moving RC cars into the air at the top lip.
 */
public class TrackRampBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<TrackRampBlock> CODEC = simpleCodec(TrackRampBlock::new);

    // Ascends toward NORTH (-Z): low at South (z=11..16), mid (z=5..11), high launch lip at North (z=0..5)
    private static final VoxelShape SHAPE_NORTH = Shapes.or(
            Block.box(0.0, 0.0, 11.0, 16.0, 4.0, 16.0),
            Block.box(0.0, 0.0, 5.0, 16.0, 8.0, 11.0),
            Block.box(0.0, 0.0, 0.0, 16.0, 12.0, 5.0)
    );
    private static final VoxelShape SHAPE_SOUTH = Shapes.or(
            Block.box(0.0, 0.0, 0.0, 16.0, 4.0, 5.0),
            Block.box(0.0, 0.0, 5.0, 16.0, 8.0, 11.0),
            Block.box(0.0, 0.0, 11.0, 16.0, 12.0, 16.0)
    );
    private static final VoxelShape SHAPE_EAST = Shapes.or(
            Block.box(0.0, 0.0, 0.0, 5.0, 4.0, 16.0),
            Block.box(5.0, 0.0, 0.0, 11.0, 8.0, 16.0),
            Block.box(11.0, 0.0, 0.0, 16.0, 12.0, 16.0)
    );
    private static final VoxelShape SHAPE_WEST = Shapes.or(
            Block.box(11.0, 0.0, 0.0, 16.0, 4.0, 16.0),
            Block.box(5.0, 0.0, 0.0, 11.0, 8.0, 16.0),
            Block.box(0.0, 0.0, 0.0, 5.0, 12.0, 16.0)
    );

    public TrackRampBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SHAPE_SOUTH;
            case EAST -> SHAPE_EAST;
            case WEST -> SHAPE_WEST;
            default -> SHAPE_NORTH;
        };
    }
}

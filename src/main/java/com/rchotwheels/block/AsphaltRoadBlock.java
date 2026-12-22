package com.rchotwheels.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Racing Asphalt Road supporting straight lanes, smooth 90-degree curved turns (left & right),
 * and wide seamless multi-lane tarmac!
 * Automatically curves when placed at perpendicular corners; Sneak + Right-Click cycles shapes.
 */
public class AsphaltRoadBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<AsphaltRoadBlock> CODEC = simpleCodec(AsphaltRoadBlock::new);
    public static final EnumProperty<RoadShape> SHAPE = EnumProperty.create("shape", RoadShape.class);

    public AsphaltRoadBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(SHAPE, RoadShape.STRAIGHT));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        RoadShape shape = detectAutoShape(level, pos, facing);
        return this.defaultBlockState().setValue(FACING, facing).setValue(SHAPE, shape);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        // Keep manually chosen/arena-placed WIDE tarmac intact, auto-curve fresh straight corners when adjacent road is placed
        if (direction.getAxis().isHorizontal() && neighborState.getBlock() instanceof AsphaltRoadBlock
                && state.getValue(SHAPE) == RoadShape.STRAIGHT) {
            RoadShape auto = detectAutoShape(level, pos, state.getValue(FACING));
            if (auto == RoadShape.CURVE_LEFT || auto == RoadShape.CURVE_RIGHT) {
                return state.setValue(SHAPE, auto);
            }
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    private static RoadShape detectAutoShape(LevelAccessor level, BlockPos pos, Direction facing) {
        boolean front = isRoad(level, pos.relative(facing));
        boolean back = isRoad(level, pos.relative(facing.getOpposite()));
        boolean right = isRoad(level, pos.relative(facing.getClockWise()));
        boolean left = isRoad(level, pos.relative(facing.getCounterClockWise()));

        int count = (front ? 1 : 0) + (back ? 1 : 0) + (right ? 1 : 0) + (left ? 1 : 0);
        if (count >= 3) {
            return RoadShape.WIDE;
        }
        if (back && right && !front && !left) {
            return RoadShape.CURVE_RIGHT;
        }
        if (back && left && !front && !right) {
            return RoadShape.CURVE_LEFT;
        }
        return RoadShape.STRAIGHT;
    }

    private static boolean isRoad(LevelAccessor level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof AsphaltRoadBlock;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hitResult) {
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                RoadShape next = state.getValue(SHAPE).nextForRoad();
                level.setBlock(pos, state.setValue(SHAPE, next), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.5F, 1.35F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SHAPE);
    }
}

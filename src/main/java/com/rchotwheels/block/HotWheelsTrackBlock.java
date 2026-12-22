package com.rchotwheels.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Hot Wheels Orange Track supporting straight lanes and smooth 90-degree curved turns!
 * Automatically curves at corners; Sneak + Right-Click cycles Straight / Curve Right / Curve Left.
 */
public class HotWheelsTrackBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<HotWheelsTrackBlock> CODEC = simpleCodec(HotWheelsTrackBlock::new);
    public static final EnumProperty<RoadShape> SHAPE = EnumProperty.create("shape", RoadShape.class);
    private static final VoxelShape SHAPE_BOX = Block.box(0.0, 0.0, 0.0, 16.0, 3.0, 16.0);

    public HotWheelsTrackBlock(Properties properties) {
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
        RoadShape shape = detectAutoShape(context.getLevel(), context.getClickedPos(), facing);
        return this.defaultBlockState().setValue(FACING, facing).setValue(SHAPE, shape);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction.getAxis().isHorizontal() && isTrackLike(neighborState)
                && state.getValue(SHAPE) == RoadShape.STRAIGHT) {
            RoadShape auto = detectAutoShape(level, pos, state.getValue(FACING));
            if (auto == RoadShape.CURVE_LEFT || auto == RoadShape.CURVE_RIGHT) {
                return state.setValue(SHAPE, auto);
            }
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    private static RoadShape detectAutoShape(LevelAccessor level, BlockPos pos, Direction facing) {
        boolean front = isTrackLike(level.getBlockState(pos.relative(facing)));
        boolean back = isTrackLike(level.getBlockState(pos.relative(facing.getOpposite())));
        boolean right = isTrackLike(level.getBlockState(pos.relative(facing.getClockWise())));
        boolean left = isTrackLike(level.getBlockState(pos.relative(facing.getCounterClockWise())));

        if (back && right && !front && !left) {
            return RoadShape.CURVE_RIGHT;
        }
        if (back && left && !front && !right) {
            return RoadShape.CURVE_LEFT;
        }
        return RoadShape.STRAIGHT;
    }

    private static boolean isTrackLike(BlockState state) {
        Block b = state.getBlock();
        return b instanceof HotWheelsTrackBlock || b instanceof TrackBoostPadBlock || b instanceof TrackRampBlock;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hitResult) {
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                RoadShape next = state.getValue(SHAPE).nextForTrack();
                level.setBlock(pos, state.setValue(SHAPE, next), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 0.5F, 1.35F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SHAPE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE_BOX;
    }
}

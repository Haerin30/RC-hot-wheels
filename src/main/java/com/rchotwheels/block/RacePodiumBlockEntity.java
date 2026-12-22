package com.rchotwheels.block;

import com.rchotwheels.registry.ModBlockEntities;
import com.rchotwheels.world.ArenaType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Stores metadata about the arena this Race Control Podium belongs to
 * (arena center, orientation, and ArenaType) so the RC Race Organizer knows the exact circuit spline!
 */
public class RacePodiumBlockEntity extends BlockEntity {
    private boolean hasArenaData = false;
    private BlockPos arenaCenter = BlockPos.ZERO;
    private Direction arenaFacing = Direction.NORTH;
    private ArenaType arenaType = ArenaType.GRAND_PRIX;

    public RacePodiumBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RACE_PODIUM.get(), pos, state);
    }

    public void setArenaData(BlockPos centerGround, Direction facing, ArenaType type) {
        this.hasArenaData = true;
        this.arenaCenter = centerGround.immutable();
        this.arenaFacing = facing.getAxis().isHorizontal() ? facing : Direction.NORTH;
        this.arenaType = type;
        setChanged();
    }

    public boolean hasArenaData() {
        return this.hasArenaData;
    }

    public BlockPos getArenaCenter() {
        return this.hasArenaData ? this.arenaCenter : this.worldPosition.below();
    }

    public Direction getArenaFacing() {
        if (this.hasArenaData) {
            return this.arenaFacing;
        }
        return getBlockState().hasProperty(RacePodiumBlock.FACING)
                ? getBlockState().getValue(RacePodiumBlock.FACING)
                : Direction.NORTH;
    }

    public @Nullable ArenaType getArenaType() {
        return this.hasArenaData ? this.arenaType : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("HasArena", this.hasArenaData);
        if (this.hasArenaData) {
            tag.putInt("ArenaX", this.arenaCenter.getX());
            tag.putInt("ArenaY", this.arenaCenter.getY());
            tag.putInt("ArenaZ", this.arenaCenter.getZ());
            tag.putInt("ArenaFacing", this.arenaFacing.get3DDataValue());
            tag.putString("ArenaType", this.arenaType.getId());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.hasArenaData = tag.getBoolean("HasArena");
        if (this.hasArenaData) {
            this.arenaCenter = new BlockPos(tag.getInt("ArenaX"), tag.getInt("ArenaY"), tag.getInt("ArenaZ"));
            Direction dir = Direction.from3DDataValue(tag.getInt("ArenaFacing"));
            this.arenaFacing = dir.getAxis().isHorizontal() ? dir : Direction.NORTH;
            this.arenaType = ArenaType.byId(tag.getString("ArenaType"));
        }
    }
}

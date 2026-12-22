package com.rchotwheels.entity;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Wall-mounted or shelf-standing Mint-in-Box Carded Hot Wheels collector display!
 */
public class CardedDisplayEntity extends Entity {
    private static final EntityDataAccessor<String> DATA_VARIANT =
            SynchedEntityData.defineId(CardedDisplayEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_FACING =
            SynchedEntityData.defineId(CardedDisplayEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_WALL_MOUNTED =
            SynchedEntityData.defineId(CardedDisplayEntity.class, EntityDataSerializers.BOOLEAN);

    public CardedDisplayEntity(EntityType<? extends CardedDisplayEntity> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_VARIANT, CarVariant.FLAME_RUNNER.getId());
        builder.define(DATA_FACING, Direction.NORTH.get3DDataValue());
        builder.define(DATA_WALL_MOUNTED, true);
    }

    public CarVariant getVariant() {
        return CarVariant.byId(this.entityData.get(DATA_VARIANT));
    }

    public void setVariant(CarVariant variant) {
        this.entityData.set(DATA_VARIANT, variant.getId());
    }

    public Direction getFacing() {
        Direction dir = Direction.from3DDataValue(this.entityData.get(DATA_FACING));
        return dir.getAxis().isHorizontal() ? dir : Direction.NORTH;
    }

    public void setFacing(Direction facing) {
        Direction horiz = facing.getAxis().isHorizontal() ? facing : Direction.NORTH;
        this.entityData.set(DATA_FACING, horiz.get3DDataValue());
        this.setYRot(horiz.toYRot());
    }

    public boolean isWallMounted() {
        return this.entityData.get(DATA_WALL_MOUNTED);
    }

    public void setWallMounted(boolean wallMounted) {
        this.entityData.set(DATA_WALL_MOUNTED, wallMounted);
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(getVariant().getCardedItem());
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isShiftKeyDown()) {
            if (!this.level().isClientSide) {
                pickupDisplay(player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isInvulnerableTo(source) || this.level().isClientSide || this.isRemoved()) {
            return false;
        }
        if (source.getEntity() instanceof Player player) {
            pickupDisplay(player);
            return true;
        }
        return false;
    }

    private void pickupDisplay(Player player) {
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.PLAYERS, 0.85F, 1.15F);
        if (!player.getAbilities().instabuild) {
            ItemStack carded = new ItemStack(getVariant().getCardedItem());
            if (!player.getInventory().add(carded)) {
                this.spawnAtLocation(carded);
            }
        }
        this.discard();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Variant")) {
            setVariant(CarVariant.byId(tag.getString("Variant")));
        }
        if (tag.contains("Facing")) {
            setFacing(Direction.from3DDataValue(tag.getInt("Facing")));
        }
        if (tag.contains("WallMounted")) {
            setWallMounted(tag.getBoolean("WallMounted"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("Variant", getVariant().getId());
        tag.putInt("Facing", getFacing().get3DDataValue());
        tag.putBoolean("WallMounted", isWallMounted());
    }
}

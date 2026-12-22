package com.rchotwheels.block;

import com.rchotwheels.entity.CarVariant;
import com.rchotwheels.item.CardedCarItem;
import com.rchotwheels.item.RcCarItem;
import com.rchotwheels.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Stores either:
 * - Up to 2 loose RC Hot Wheels cars (Slot 0 = lower shelf, Slot 1 = upper glass shelf), OR
 * - 1 Mint-in-Box Carded Hot Wheels pack (centered vertically inside the glass vitrine in Slot 0).
 */
public class RcGlassCaseBlockEntity extends BlockEntity {
    public static final int SLOT_COUNT = 2;
    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);

    public RcGlassCaseBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RC_GLASS_CASE.get(), pos, state);
    }

    public ItemStack getItem(int slot) {
        if (slot < 0 || slot >= SLOT_COUNT) {
            return ItemStack.EMPTY;
        }
        return this.items.get(slot);
    }

    public boolean isEmpty() {
        return this.items.get(0).isEmpty() && this.items.get(1).isEmpty();
    }

    public boolean hasCardedPack() {
        return this.items.get(0).getItem() instanceof CardedCarItem;
    }

    /**
     * Attempts to place a loose RC car or Carded Hot Wheels pack into the display case.
     *
     * @param stack       The stack held by the player (not mutated; caller shrinks if true).
     * @param preferUpper True if the player clicked the upper half of the display case.
     * @return true if placed into the case.
     */
    public boolean tryInsert(ItemStack stack, boolean preferUpper) {
        if (stack.getItem() instanceof CardedCarItem) {
            // Carded pack takes the full vertical vitrine space
            if (!isEmpty()) {
                return false;
            }
            this.items.set(0, stack.copyWithCount(1));
            markUpdated();
            return true;
        }

        if (stack.getItem() instanceof RcCarItem) {
            if (hasCardedPack()) {
                return false;
            }
            int first = preferUpper ? 1 : 0;
            int second = preferUpper ? 0 : 1;
            if (this.items.get(first).isEmpty()) {
                this.items.set(first, stack.copyWithCount(1));
                markUpdated();
                return true;
            }
            if (this.items.get(second).isEmpty()) {
                this.items.set(second, stack.copyWithCount(1));
                markUpdated();
                return true;
            }
        }

        return false;
    }

    /**
     * Removes and returns an item from the display case (preferring the clicked shelf if occupied).
     */
    public ItemStack takeItem(boolean preferUpper) {
        if (hasCardedPack()) {
            ItemStack out = this.items.get(0).copy();
            this.items.set(0, ItemStack.EMPTY);
            markUpdated();
            return out;
        }
        int first = preferUpper ? 1 : 0;
        int second = preferUpper ? 0 : 1;
        if (!this.items.get(first).isEmpty()) {
            ItemStack out = this.items.get(first).copy();
            this.items.set(first, ItemStack.EMPTY);
            markUpdated();
            return out;
        }
        if (!this.items.get(second).isEmpty()) {
            ItemStack out = this.items.get(second).copy();
            this.items.set(second, ItemStack.EMPTY);
            markUpdated();
            return out;
        }
        return ItemStack.EMPTY;
    }

    public void dropContents(Level level, BlockPos pos) {
        Containers.dropContents(level, pos, this.items);
        this.items.clear();
    }

    public static @Nullable CarVariant getVariantOf(ItemStack stack) {
        if (stack.getItem() instanceof RcCarItem car) {
            return car.getVariant();
        }
        if (stack.getItem() instanceof CardedCarItem carded) {
            return carded.getVariant();
        }
        return null;
    }

    private void markUpdated() {
        setChanged();
        if (this.level != null && !this.level.isClientSide) {
            BlockState current = getBlockState();
            if (current.hasProperty(RcGlassCaseBlock.HAS_CARDED)) {
                boolean carded = hasCardedPack();
                if (current.getValue(RcGlassCaseBlock.HAS_CARDED) != carded) {
                    current = current.setValue(RcGlassCaseBlock.HAS_CARDED, carded);
                    this.level.setBlock(this.worldPosition, current, Block.UPDATE_ALL);
                }
            }
            this.level.sendBlockUpdated(this.worldPosition, current, current, Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, this.items, true, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.items.clear();
        ContainerHelper.loadAllItems(tag, this.items, registries);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

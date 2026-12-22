package com.rchotwheels.block;

import com.rchotwheels.registry.ModBlockEntities;
import com.rchotwheels.registry.ModVillagers;
import com.rchotwheels.world.ArenaType;
import com.rchotwheels.world.GrandPrixArenaLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Drives the live block-by-block Grand Prix Stadium construction while directing a Villager builder
 * around the site with arm swings, hammer sounds, and placement dust!
 */
public class ArenaSiteBlockEntity extends BlockEntity {
    public static final String BUILDING_TAG = "rchotwheels_building_arena";

    private ArenaType arenaType = ArenaType.GRAND_PRIX;
    private @Nullable List<GrandPrixArenaLayout.Placement> plan = null;
    private int currentIndex = 0;
    private @Nullable UUID builderVillagerUuid = null;
    private @Nullable UUID ownerPlayerUuid = null;
    private int lastReportedDecile = -1;
    private int tickCounter = 0;

    public ArenaSiteBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ARENA_SITE.get(), pos, state);
    }

    public void initializeSite(ServerLevel level, @Nullable ServerPlayer owner, ArenaType type) {
        this.arenaType = type;
        if (owner != null) {
            this.ownerPlayerUuid = owner.getUUID();
        }
        ensurePlan();
        recruitOrSpawnBuilder(level);
        setChanged();
    }

    private void ensurePlan() {
        if (this.plan == null) {
            Direction facing = getBlockState().hasProperty(ArenaSiteBlock.FACING)
                    ? getBlockState().getValue(ArenaSiteBlock.FACING)
                    : Direction.NORTH;
            this.plan = this.arenaType.generate(this.worldPosition.below(), facing);
        }
    }

    private void recruitOrSpawnBuilder(ServerLevel level) {
        AABB search = new AABB(this.worldPosition).inflate(44.0, 16.0, 44.0);
        List<Villager> villagers = level.getEntitiesOfClass(Villager.class, search,
                v -> !v.isRemoved() && !v.isBaby()
                        && !v.getTags().contains(BUILDING_TAG)
                        && !v.getTags().contains(RacePodiumBlockEntity.ARENA_PLAYER_TAG)
                        && !v.getTags().contains(BattlePodiumBlockEntity.BATTLE_NPC_TAG));

        Villager chosen = villagers.stream()
                .min(Comparator
                        .comparing((Villager v) -> v.getVillagerData().getProfession() != ModVillagers.RC_DEALER.get())
                        .thenComparingDouble(v -> v.distanceToSqr(this.worldPosition.getCenter())))
                .orElse(null);

        if (chosen == null) {
            // Spawn a dedicated RC Hot Wheels Dealer builder right beside the stake!
            chosen = EntityType.VILLAGER.create(level);
            if (chosen != null) {
                chosen.setVillagerData(chosen.getVillagerData().setProfession(ModVillagers.RC_DEALER.get()));
                chosen.moveTo(this.worldPosition.getX() + 2.5, this.worldPosition.getY(), this.worldPosition.getZ() + 0.5, 0.0F, 0.0F);
                level.addFreshEntity(chosen);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        chosen.getX(), chosen.getY() + 1.2, chosen.getZ(), 12, 0.4, 0.5, 0.4, 0.05);
            }
        }

        if (chosen != null) {
            chosen.addTag(BUILDING_TAG);
            this.builderVillagerUuid = chosen.getUUID();
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ArenaSiteBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        be.tickConstruction(serverLevel);
    }

    private void tickConstruction(ServerLevel level) {
        ensurePlan();
        if (this.plan == null || this.plan.isEmpty()) {
            finishConstruction(level);
            return;
        }

        this.tickCounter++;

        Villager builder = resolveBuilder(level);
        if (builder == null && this.tickCounter % 40 == 1) {
            recruitOrSpawnBuilder(level);
            builder = resolveBuilder(level);
        }

        int budget = (this.currentIndex < this.plan.size() && this.plan.get(this.currentIndex).isClearing())
                ? this.arenaType.getClearPerTick()
                : this.arenaType.getBuildPerTick();
        int placedThisTick = 0;
        int scannedThisTick = 0;
        BlockPos lastPlacedPos = null;
        BlockState lastPlacedState = null;

        while (this.currentIndex < this.plan.size() && placedThisTick < budget && scannedThisTick < 1400) {
            GrandPrixArenaLayout.Placement step = this.plan.get(this.currentIndex);
            this.currentIndex++;
            scannedThisTick++;

            BlockPos target = step.worldPos();
            if (!level.isLoaded(target)) {
                continue;
            }
            BlockState existing = level.getBlockState(target);
            BlockState desired = step.state();

            if (existing.getDestroySpeed(level, target) < 0.0F) {
                continue;
            }
            if (existing.equals(desired)) {
                continue;
            }

            level.setBlock(target, desired, Block.UPDATE_ALL);
            placedThisTick++;
            if (!desired.isAir()) {
                lastPlacedPos = target;
                lastPlacedState = desired;
            }
        }

        // Animate the Villager Builder walking toward the active work zone & swinging arms!
        if (builder != null && lastPlacedPos != null) {
            if (this.tickCounter % 12 == 0) {
                BlockPos walkTarget = new BlockPos(lastPlacedPos.getX(), this.worldPosition.getY(), lastPlacedPos.getZ());
                builder.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(walkTarget, 0.85F, 3));
                builder.getNavigation().moveTo(walkTarget.getX() + 0.5, walkTarget.getY(), walkTarget.getZ() + 0.5, 0.85);
            }
            if (this.tickCounter % 8 == 0) {
                builder.swing(InteractionHand.MAIN_HAND);
                builder.getLookControl().setLookAt(lastPlacedPos.getX() + 0.5, lastPlacedPos.getY() + 0.5, lastPlacedPos.getZ() + 0.5);
            }
        }

        // Audio & construction dust particles on placed blocks
        if (lastPlacedPos != null && lastPlacedState != null && this.tickCounter % 3 == 0) {
            level.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, lastPlacedState),
                    lastPlacedPos.getX() + 0.5, lastPlacedPos.getY() + 0.8, lastPlacedPos.getZ() + 0.5,
                    5, 0.35, 0.25, 0.35, 0.06
            );
            if (this.tickCounter % 6 == 0) {
                level.playSound(null, lastPlacedPos,
                        lastPlacedState.getSoundType(level, lastPlacedPos, builder).getPlaceSound(),
                        SoundSource.BLOCKS, 0.55F, 0.9F + level.random.nextFloat() * 0.25F);
            }
            if (this.tickCounter % 24 == 0 && builder != null) {
                level.playSound(null, builder.blockPosition(),
                        SoundEvents.VILLAGER_WORK_TOOLSMITH, SoundSource.NEUTRAL, 0.7F, 1.05F);
            }
        }

        // Action-bar progress updates every 10%
        int pct = (int) Math.floor((this.currentIndex * 100.0) / this.plan.size());
        int decile = pct / 10;
        if (decile > this.lastReportedDecile && decile < 10) {
            this.lastReportedDecile = decile;
            notifyOwner(level, Component.translatable("message.rchotwheels.arena_progress", decile * 10)
                    .withStyle(ChatFormatting.GOLD));
        }

        setChanged();

        if (this.currentIndex >= this.plan.size()) {
            finishConstruction(level);
        }
    }

    private void finishConstruction(ServerLevel level) {
        Direction facing = getBlockState().hasProperty(ArenaSiteBlock.FACING)
                ? getBlockState().getValue(ArenaSiteBlock.FACING)
                : Direction.NORTH;

        // Guide the builder villager neatly to the Pit Lane behind the newly built RC Stall!
        Villager builder = resolveBuilder(level);
        if (builder != null) {
            builder.removeTag(BUILDING_TAG);
            BlockPos pitSpot = GrandPrixArenaLayout.toWorld(
                    this.worldPosition.below(),
                    this.arenaType.getPitLocalX(), 1, this.arenaType.getPitLocalZ(),
                    facing);
            builder.teleportTo(pitSpot.getX() + 0.5, pitSpot.getY(), pitSpot.getZ() + 0.5);
            builder.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        }

        // Configure the newly built Podium & spawn the matching Organizer (Race or Military Battle)!
        BlockPos podiumPos = GrandPrixArenaLayout.toWorld(
                this.worldPosition.below(),
                this.arenaType.getPodiumLocalX(), 1, this.arenaType.getPodiumLocalZ(),
                facing);
        if (this.arenaType == ArenaType.BATTLE_ARENA) {
            if (level.getBlockEntity(podiumPos) instanceof BattlePodiumBlockEntity battleBe) {
                battleBe.setArenaData(this.worldPosition.below(), facing);
            }
            if (builder != null) {
                builder.setVillagerData(builder.getVillagerData().setProfession(ModVillagers.MILITARY_DEALER.get()));
            }
            Villager organizer = EntityType.VILLAGER.create(level);
            if (organizer != null) {
                organizer.setVillagerData(organizer.getVillagerData().setProfession(ModVillagers.BATTLE_ORGANIZER.get()));
                BlockPos orgPos = podiumPos.relative(GrandPrixArenaLayout.rotateDir(Direction.SOUTH, facing));
                organizer.moveTo(orgPos.getX() + 0.5, orgPos.getY(), orgPos.getZ() + 0.5, facing.toYRot(), 0.0F);
                level.addFreshEntity(organizer);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        organizer.getX(), organizer.getY() + 1.2, organizer.getZ(), 10, 0.35, 0.4, 0.35, 0.05);
            }
        } else {
            if (level.getBlockEntity(podiumPos) instanceof RacePodiumBlockEntity podiumBe) {
                podiumBe.setArenaData(this.worldPosition.below(), facing, this.arenaType);
            }
            Villager organizer = EntityType.VILLAGER.create(level);
            if (organizer != null) {
                organizer.setVillagerData(organizer.getVillagerData().setProfession(ModVillagers.RACE_ORGANIZER.get()));
                BlockPos orgPos = podiumPos.relative(GrandPrixArenaLayout.rotateDir(Direction.SOUTH, facing));
                organizer.moveTo(orgPos.getX() + 0.5, orgPos.getY(), orgPos.getZ() + 0.5, facing.toYRot(), 0.0F);
                level.addFreshEntity(organizer);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        organizer.getX(), organizer.getY() + 1.2, organizer.getZ(), 10, 0.35, 0.4, 0.35, 0.05);
            }
        }

        // Celebration fanfare & sparkles at the Start/Finish Archway!
        BlockPos archPos = GrandPrixArenaLayout.toWorld(
                this.worldPosition.below(),
                this.arenaType.getArchLocalX(), 6, this.arenaType.getArchLocalZ(),
                facing);
        level.playSound(null, archPos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9F, 1.05F);
        level.sendParticles(ParticleTypes.FIREWORK, archPos.getX() + 0.5, archPos.getY() + 1.0, archPos.getZ() + 0.5,
                28, 2.0, 1.0, 2.0, 0.12);

        notifyOwner(level, Component.translatable("message.rchotwheels.arena_complete")
                .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));

        // Remove the temporary construction stake cleanly
        level.setBlock(this.worldPosition, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    public void cancelConstruction(ServerLevel level) {
        Villager builder = resolveBuilder(level);
        if (builder != null) {
            builder.removeTag(BUILDING_TAG);
        }
    }

    private @Nullable Villager resolveBuilder(ServerLevel level) {
        if (this.builderVillagerUuid == null) {
            return null;
        }
        Entity e = level.getEntity(this.builderVillagerUuid);
        return (e instanceof Villager v && !v.isRemoved()) ? v : null;
    }

    private void notifyOwner(ServerLevel level, Component msg) {
        if (this.ownerPlayerUuid != null) {
            Entity e = level.getEntity(this.ownerPlayerUuid);
            if (e instanceof ServerPlayer sp) {
                sp.displayClientMessage(msg, true);
                return;
            }
        }
        for (ServerPlayer player : level.getPlayers(p -> p.distanceToSqr(this.worldPosition.getCenter()) < 48.0 * 48.0)) {
            player.displayClientMessage(msg, true);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("ArenaType", this.arenaType.getId());
        tag.putInt("CurrentIndex", this.currentIndex);
        tag.putInt("LastDecile", this.lastReportedDecile);
        if (this.builderVillagerUuid != null) {
            tag.putUUID("BuilderUuid", this.builderVillagerUuid);
        }
        if (this.ownerPlayerUuid != null) {
            tag.putUUID("OwnerUuid", this.ownerPlayerUuid);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.arenaType = ArenaType.byId(tag.getString("ArenaType"));
        this.currentIndex = tag.getInt("CurrentIndex");
        this.lastReportedDecile = tag.getInt("LastDecile");
        this.builderVillagerUuid = tag.hasUUID("BuilderUuid") ? tag.getUUID("BuilderUuid") : null;
        this.ownerPlayerUuid = tag.hasUUID("OwnerUuid") ? tag.getUUID("OwnerUuid") : null;
    }
}

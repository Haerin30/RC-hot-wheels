package com.rchotwheels.item;

import com.rchotwheels.entity.CarVariant;
import com.rchotwheels.entity.CardedDisplayEntity;
import com.rchotwheels.network.CardUnboxPayload;
import com.rchotwheels.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Real-life Mint-in-Box Carded Hot Wheels Blister Pack!
 * - Right-Click on a wall or shelf block to mount & display Mint-in-Box.
 * - Hold Right-Click in the air (or Sneak + Hold Right-Click) to rip open the blister pack with animation!
 */
public class CardedCarItem extends Item {
    public static final int UNBOX_DURATION_TICKS = 22;

    private final CarVariant variant;

    public CardedCarItem(CarVariant variant, Properties properties) {
        super(properties);
        this.variant = variant;
    }

    public CarVariant getVariant() {
        return variant;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return UNBOX_DURATION_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        // Custom first-person peel/tear animation is applied in RenderHandEvent
        return UseAnim.NONE;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();

        // Sneak + Right-Click starts the hold-to-open tearing animation even while looking at a block
        if (player != null && player.isShiftKeyDown()) {
            player.startUsingItem(context.getHand());
            return InteractionResult.CONSUME;
        }

        Direction clickedFace = context.getClickedFace();
        if (clickedFace == Direction.DOWN) {
            return InteractionResult.PASS;
        }

        BlockPos clickedPos = context.getClickedPos();
        boolean wallMounted = clickedFace.getAxis().isHorizontal();
        Direction facing = wallMounted
                ? clickedFace
                : (player != null ? player.getDirection().getOpposite() : Direction.NORTH);

        Vec3 spawnPos;
        if (wallMounted) {
            Vec3 center = Vec3.atCenterOf(clickedPos);
            spawnPos = new Vec3(
                    center.x + clickedFace.getStepX() * 0.54,
                    center.y - 0.34,
                    center.z + clickedFace.getStepZ() * 0.54
            );
        } else {
            Vec3 clickLoc = context.getClickLocation();
            spawnPos = new Vec3(clickLoc.x, clickLoc.y + 0.01, clickLoc.z);
        }

        if (!level.isClientSide) {
            CardedDisplayEntity display = ModEntities.CARDED_DISPLAY.get().create(level);
            if (display == null) {
                return InteractionResult.FAIL;
            }
            display.setVariant(this.variant);
            display.setFacing(facing);
            display.setWallMounted(wallMounted);
            display.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, facing.toYRot(), 0.0F);
            level.addFreshEntity(display);

            level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z,
                    SoundEvents.ITEM_FRAME_PLACE, SoundSource.PLAYERS, 0.9F, 1.15F);

            if (player != null && !player.getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        int elapsed = UNBOX_DURATION_TICKS - remainingUseDuration;
        float progress = Math.min(1.0F, elapsed / (float) UNBOX_DURATION_TICKS);

        // Rising cardboard-tear & plastic-crinkle audio cues
        if (elapsed == 3 || elapsed == 9 || elapsed == 15) {
            level.playSound(
                    entity instanceof Player p ? p : null,
                    entity.getX(), entity.getY(), entity.getZ(),
                    SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS,
                    0.75F + progress * 0.25F,
                    0.85F + progress * 0.65F
            );
        }

        // Spawn flying cardboard/blister tear particles right in front of the player
        if (level.isClientSide && elapsed >= 3 && elapsed % 2 == 0) {
            Vec3 look = entity.getLookAngle();
            Vec3 origin = entity.getEyePosition().add(look.scale(0.65)).add(0.0, -0.18, 0.0);
            ItemParticleOption cardCrumbs = new ItemParticleOption(ParticleTypes.ITEM, stack);
            int count = elapsed > 14 ? 4 : 2;
            for (int i = 0; i < count; i++) {
                double vx = (level.random.nextDouble() - 0.5) * 0.14;
                double vy = 0.04 + level.random.nextDouble() * 0.09;
                double vz = (level.random.nextDouble() - 0.5) * 0.14;
                level.addParticle(cardCrumbs, origin.x, origin.y, origin.z, vx, vy, vz);
            }
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return stack;
        }

        if (!level.isClientSide) {
            // Celebratory pop & chime sound!
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.5F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.75F, 1.35F);

            if (this.variant == CarVariant.BUGATTI || this.variant == CarVariant.F1_RACER || this.variant == CarVariant.LAMBORGHINI) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.55F, 1.45F);
            }

            if (level instanceof ServerLevel serverLevel) {
                Vec3 look = player.getLookAngle();
                Vec3 burst = player.getEyePosition().add(look.scale(0.85)).add(0.0, -0.15, 0.0);
                serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack),
                        burst.x, burst.y, burst.z, 14, 0.18, 0.18, 0.18, 0.12);
                serverLevel.sendParticles(
                        this.variant == CarVariant.BUGATTI ? ParticleTypes.END_ROD : ParticleTypes.HAPPY_VILLAGER,
                        burst.x, burst.y, burst.z, 14, 0.3, 0.28, 0.3, 0.08);
            }

            ItemStack unboxedCar = new ItemStack(this.variant.getLooseCarItem());
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            if (!player.getInventory().add(unboxedCar)) {
                player.drop(unboxedCar, false);
            }

            player.displayClientMessage(
                    Component.translatable("message.rchotwheels.unboxed", unboxedCar.getHoverName())
                            .withStyle(this.variant.getRarityColor()),
                    true
            );

            // Trigger the client-side collector reveal animation!
            if (player instanceof ServerPlayer serverPlayer) {
                PacketDistributor.sendToPlayer(serverPlayer, new CardUnboxPayload(this.variant.getId()));
            }
        }

        return stack;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return this.variant == CarVariant.BUGATTI;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.literal("MINT IN BOX • " + this.variant.getRarityLabel())
                .withStyle(this.variant.getRarityColor(), ChatFormatting.BOLD));
        tooltipComponents.add(Component.translatable("tooltip.rchotwheels.carded.display")
                .withStyle(ChatFormatting.AQUA));
        tooltipComponents.add(Component.translatable("tooltip.rchotwheels.carded.open")
                .withStyle(ChatFormatting.YELLOW));
    }
}

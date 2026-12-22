package com.rchotwheels.item;

import com.rchotwheels.entity.CarVariant;
import com.rchotwheels.network.CardUnboxPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Sealed Mystery RC Hot Wheels Card Pack!
 * Hold Right-Click to rip open and reveal a random Mint-in-Box Carded RC Car,
 * weighted so stronger/faster castings are progressively rarer to pull:
 * - Flame Runner (Common): 36%
 * - Porsche 911 GT3 (Rare): 22%
 * - McLaren P1 (Rare): 18%
 * - Lamborghini Aventador (Epic): 12%
 * - Formula 1 Racer (Epic): 8%
 * - Bugatti Chiron (Legendary): 4%
 */
public class MysteryCardItem extends Item {
    public static final int UNBOX_DURATION_TICKS = 24;

    private static final int WEIGHT_FLAME_RUNNER = 36;
    private static final int WEIGHT_PORSCHE = 22;
    private static final int WEIGHT_MCLAREN = 18;
    private static final int WEIGHT_LAMBORGHINI = 12;
    private static final int WEIGHT_F1 = 8;
    private static final int WEIGHT_BUGATTI = 4;
    private static final int TOTAL_WEIGHT = WEIGHT_FLAME_RUNNER + WEIGHT_PORSCHE + WEIGHT_MCLAREN
            + WEIGHT_LAMBORGHINI + WEIGHT_F1 + WEIGHT_BUGATTI;

    public MysteryCardItem(Properties properties) {
        super(properties);
    }

    public static CarVariant rollWeightedVariant(RandomSource random) {
        int roll = random.nextInt(TOTAL_WEIGHT);
        if ((roll -= WEIGHT_FLAME_RUNNER) < 0) return CarVariant.FLAME_RUNNER;
        if ((roll -= WEIGHT_PORSCHE) < 0) return CarVariant.PORSCHE_GT;
        if ((roll -= WEIGHT_MCLAREN) < 0) return CarVariant.MCLAREN;
        if ((roll -= WEIGHT_LAMBORGHINI) < 0) return CarVariant.LAMBORGHINI;
        if ((roll -= WEIGHT_F1) < 0) return CarVariant.F1_RACER;
        return CarVariant.BUGATTI;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return UNBOX_DURATION_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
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

        if (elapsed == 3 || elapsed == 10 || elapsed == 17) {
            level.playSound(
                    entity instanceof Player p ? p : null,
                    entity.getX(), entity.getY(), entity.getZ(),
                    SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS,
                    0.80F + progress * 0.25F,
                    0.90F + progress * 0.70F
            );
        }

        if (level.isClientSide && elapsed >= 3 && elapsed % 2 == 0) {
            Vec3 look = entity.getLookAngle();
            Vec3 origin = entity.getEyePosition().add(look.scale(0.65)).add(0.0, -0.18, 0.0);
            ItemParticleOption crumbs = new ItemParticleOption(ParticleTypes.ITEM, stack);
            int count = elapsed > 15 ? 4 : 2;
            for (int i = 0; i < count; i++) {
                double vx = (level.random.nextDouble() - 0.5) * 0.15;
                double vy = 0.04 + level.random.nextDouble() * 0.10;
                double vz = (level.random.nextDouble() - 0.5) * 0.15;
                level.addParticle(crumbs, origin.x, origin.y, origin.z, vx, vy, vz);
            }
            if (elapsed > 12) {
                level.addParticle(ParticleTypes.ENCHANT, origin.x, origin.y + 0.05, origin.z,
                        (level.random.nextDouble() - 0.5) * 0.2, 0.08, (level.random.nextDouble() - 0.5) * 0.2);
            }
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return stack;
        }

        if (!level.isClientSide) {
            CarVariant pulled = rollWeightedVariant(level.random);
            ItemStack rewardCard = new ItemStack(pulled.getCardedItem(), 1);

            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.55F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.85F, 1.35F);

            if (pulled == CarVariant.BUGATTI) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9F, 1.15F);
            } else if (pulled == CarVariant.F1_RACER || pulled == CarVariant.LAMBORGHINI) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.75F, 1.4F);
            }

            if (level instanceof ServerLevel serverLevel) {
                Vec3 look = player.getLookAngle();
                Vec3 burst = player.getEyePosition().add(look.scale(0.85)).add(0.0, -0.15, 0.0);
                serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack),
                        burst.x, burst.y, burst.z, 16, 0.2, 0.2, 0.2, 0.13);
                var sparkle = (pulled == CarVariant.BUGATTI)
                        ? ParticleTypes.FIREWORK
                        : ((pulled == CarVariant.F1_RACER || pulled == CarVariant.LAMBORGHINI)
                        ? ParticleTypes.END_ROD
                        : ParticleTypes.HAPPY_VILLAGER);
                serverLevel.sendParticles(sparkle, burst.x, burst.y, burst.z, 18, 0.35, 0.3, 0.35, 0.09);
            }

            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            if (!player.getInventory().add(rewardCard)) {
                player.drop(rewardCard, false);
            }

            player.displayClientMessage(
                    Component.translatable("message.rchotwheels.mystery_pulled",
                                    pulled.getRarityLabel().toUpperCase(),
                                    rewardCard.getHoverName())
                            .withStyle(pulled.getRarityColor(), ChatFormatting.BOLD),
                    true
            );

            // Trigger celebratory collector reveal animation on the client!
            if (player instanceof ServerPlayer serverPlayer) {
                PacketDistributor.sendToPlayer(serverPlayer, new CardUnboxPayload(pulled.getId()));
            }
        }

        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("tooltip.rchotwheels.mystery_card.title")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        tooltipComponents.add(Component.translatable("tooltip.rchotwheels.mystery_card.open")
                .withStyle(ChatFormatting.YELLOW));
        tooltipComponents.add(Component.translatable("tooltip.rchotwheels.mystery_card.odds")
                .withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable("tooltip.rchotwheels.mystery_card.rare_note")
                .withStyle(ChatFormatting.DARK_PURPLE));
    }
}

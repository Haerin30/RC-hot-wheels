package com.rchotwheels.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.rchotwheels.entity.CarVariant;
import com.rchotwheels.item.CardedCarItem;
import com.rchotwheels.item.MysteryCardItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Handles both phases of the Carded Hot Wheels unboxing animation:
 * 1. First-person hold-to-rip peel & shake animation via RenderHandEvent.
 * 2. Post-unbox celebratory split-card & elastic car showcase reveal in the HUD!
 */
public final class CardUnboxAnimation {
    private static final float REVEAL_DURATION_SEC = 2.35F;

    private static @Nullable CarVariant activeVariant = null;
    private static long revealStartNanos = 0L;

    private CardUnboxAnimation() {}

    public static void trigger(CarVariant variant) {
        activeVariant = variant;
        revealStartNanos = System.nanoTime();
    }

    public static void clear() {
        activeVariant = null;
        revealStartNanos = 0L;
    }

    /**
     * Phase 1: Procedural first-person tearing/peeling animation while holding Right-Click on a Carded pack.
     */
    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || !player.isUsingItem() || player.getUsedItemHand() != event.getHand()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        boolean isCarded = stack.getItem() instanceof CardedCarItem;
        boolean isMystery = stack.getItem() instanceof MysteryCardItem;
        if (!isCarded && !isMystery) {
            return;
        }

        int totalDuration = isMystery ? MysteryCardItem.UNBOX_DURATION_TICKS : CardedCarItem.UNBOX_DURATION_TICKS;
        float partialTick = event.getPartialTick();
        float usedTicks = (totalDuration - player.getUseItemRemainingTicks()) + partialTick;
        float progress = Mth.clamp(usedTicks / (float) totalDuration, 0.0F, 1.0F);
        float easeOut = 1.0F - (1.0F - progress) * (1.0F - progress);

        boolean rightHand = (event.getHand() == InteractionHand.MAIN_HAND)
                ? (player.getMainArm() == HumanoidArm.RIGHT)
                : (player.getMainArm() == HumanoidArm.LEFT);
        float sideSign = rightHand ? 1.0F : -1.0F;

        PoseStack pose = event.getPoseStack();

        // Pull card smoothly toward center-screen so the player sees the pack tearing open!
        float pullX = -sideSign * 0.24F * easeOut;
        float pullY = 0.08F * easeOut;
        float pullZ = -0.14F * easeOut;

        // Escalating high-frequency shake as the plastic blister strains to rip free
        float shakeAmp = 0.008F + (progress * progress) * 0.032F;
        float shakeX = Mth.sin(usedTicks * 2.8F) * shakeAmp;
        float shakeY = Mth.cos(usedTicks * 3.5F) * shakeAmp * 0.7F;

        // Dramatic peel tilt & final pop tension swell
        float peelRoll = sideSign * (14.0F * easeOut + Mth.sin(usedTicks * 2.4F) * 8.0F * progress);
        float peelPitch = -18.0F * easeOut - (progress > 0.75F ? (progress - 0.75F) * 65.0F : 0.0F);
        float swell = 1.0F + 0.16F * easeOut + (progress > 0.82F ? (progress - 0.82F) * 0.7F : 0.0F);

        pose.translate(pullX + shakeX, pullY + shakeY, pullZ);
        pose.mulPose(Axis.ZP.rotationDegrees(peelRoll));
        pose.mulPose(Axis.XP.rotationDegrees(peelPitch));
        pose.scale(swell, swell, swell);
    }

    /**
     * Phase 2: Renders the tear-progress bar while ripping + the bouncy post-unbox reveal flourish!
     */
    public static void renderHud(GuiGraphics gui) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.options.hideGui) {
            return;
        }

        // Subtle "RIPPING OPEN..." progress bar right below crosshair while holding Right-Click
        if (player.isUsingItem()) {
            ItemStack usedStack = player.getUseItem();
            if (usedStack.getItem() instanceof CardedCarItem carded) {
                float used = CardedCarItem.UNBOX_DURATION_TICKS - player.getUseItemRemainingTicks();
                float progress = Mth.clamp(used / (float) CardedCarItem.UNBOX_DURATION_TICKS, 0.0F, 1.0F);
                renderRippingBar(gui, mc.font, "OPENING PACK...", 0xFF000000 | carded.getVariant().getPrimaryColor(), progress);
            } else if (usedStack.getItem() instanceof MysteryCardItem) {
                float used = MysteryCardItem.UNBOX_DURATION_TICKS - player.getUseItemRemainingTicks();
                float progress = Mth.clamp(used / (float) MysteryCardItem.UNBOX_DURATION_TICKS, 0.0F, 1.0F);
                renderRippingBar(gui, mc.font, "OPENING MYSTERY PACK...", 0xFFFFC82E, progress);
            }
        }

        // Celebratory pop-open showcase reveal after unboxing completes
        if (activeVariant != null) {
            float elapsedSec = (System.nanoTime() - revealStartNanos) / 1_000_000_000.0F;
            if (elapsedSec >= REVEAL_DURATION_SEC) {
                activeVariant = null;
                return;
            }
            renderUnboxReveal(gui, mc.font, activeVariant, elapsedSec);
        }
    }

    private static void renderRippingBar(GuiGraphics gui, Font font, String label, int barColor, float progress) {
        int cx = gui.guiWidth() / 2;
        int cy = gui.guiHeight() / 2 + 22;
        int w = 84;
        int h = 6;

        int labelW = font.width(label);
        gui.drawString(font, label, cx - labelW / 2, cy - 11, 0xFFFFE066, true);

        gui.fill(cx - w / 2 - 1, cy - 1, cx + w / 2 + 1, cy + h + 1, 0xCC0D1018);
        gui.fill(cx - w / 2, cy, cx + w / 2, cy + h, 0xFF232836);
        int fillW = Math.round(w * progress);
        if (fillW > 0) {
            gui.fill(cx - w / 2, cy, cx - w / 2 + fillW, cy + h, barColor);
            gui.fill(cx - w / 2, cy, cx - w / 2 + fillW, cy + 2, 0x66FFFFFF);
        }
    }

    private static void renderUnboxReveal(GuiGraphics gui, Font font, CarVariant variant, float t) {
        int cx = gui.guiWidth() / 2;
        int cy = Math.round(gui.guiHeight() * 0.34F);

        // Fade out gently over the final 0.45s
        float fade = t > (REVEAL_DURATION_SEC - 0.45F)
                ? Mth.clamp((REVEAL_DURATION_SEC - t) / 0.45F, 0.0F, 1.0F)
                : 1.0F;
        int alpha = Math.round(fade * 255.0F);
        if (alpha <= 4) {
            return;
        }

        int primary = variant.getPrimaryColor();
        ItemStack carStack = new ItemStack(variant.getLooseCarItem());
        ItemStack cardStack = new ItemStack(variant.getCardedItem());

        // 1. Bursting radiant flash ring & sparks during first 0.55s
        if (t < 0.65F) {
            float burstP = t / 0.65F;
            int burstAlpha = Math.round((1.0F - burstP) * 180.0F);
            int radius = Math.round(18 + burstP * 46);
            int ringColor = (burstAlpha << 24) | primary;
            gui.fill(cx - radius, cy - 2, cx + radius, cy + 2, ringColor);
            gui.fill(cx - 2, cy - radius, cx + 2, cy + radius, ringColor);

            // 8 flying confetti/spark dots radiating outward
            for (int i = 0; i < 8; i++) {
                double ang = (Math.PI * 2.0 * i) / 8.0 + burstP * 0.55;
                int sx = cx + (int) Math.round(Math.cos(ang) * (14 + burstP * 54));
                int sy = cy + (int) Math.round(Math.sin(ang) * (14 + burstP * 38));
                int sparkCol = ((i % 2 == 0) ? ((burstAlpha << 24) | 0xFFE64A) : ((burstAlpha << 24) | primary));
                gui.fill(sx - 2, sy - 2, sx + 2, sy + 2, sparkCol);
            }
        }

        // 2. Torn card & plastic blister halves flying apart left and right (0.0s -> 0.65s)!
        if (t < 0.65F) {
            float splitP = t / 0.65F;
            float ease = 1.0F - (1.0F - splitP) * (1.0F - splitP);
            float splitAlpha = 1.0F - splitP;
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, splitAlpha);

            // Left torn cardboard half flying left & spinning counter-clockwise
            PoseStack pose = gui.pose();
            pose.pushPose();
            pose.translate(cx - 12.0F - ease * 58.0F, cy + ease * 18.0F, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(-20.0F - ease * 65.0F));
            float s = 2.0F * (1.0F - splitP * 0.35F);
            pose.scale(s, s, 1.0F);
            gui.renderItem(cardStack, -8, -8);
            pose.popPose();

            // Right glossy plastic blister shell flying right & spinning clockwise
            pose.pushPose();
            pose.translate(cx + 12.0F + ease * 58.0F, cy - 4.0F + ease * 22.0F, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(22.0F + ease * 72.0F));
            pose.scale(s * 0.9F, s * 0.9F, 1.0F);
            int blisterTint = (Math.round(splitAlpha * 165.0F) << 24) | 0xD8F2FF;
            gui.fill(-6, -8, 6, 8, blisterTint);
            gui.fill(-5, -7, 5, -6, (Math.round(splitAlpha * 220.0F) << 24) | 0xFFFFFF);
            pose.popPose();

            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }

        // 3. Elastic spring-bounce showcase of the newly unboxed RC Car!
        float popP = Mth.clamp(t / 0.45F, 0.0F, 1.0F);
        float elasticScale = elasticOut(popP) * 3.15F;
        if (fade < 1.0F) {
            elasticScale *= (0.75F + 0.25F * fade);
        }
        float bob = Mth.sin(t * 5.2F) * 2.5F;
        float tilt = Mth.sin(t * 3.6F) * 5.0F;

        // Soft glowing collector backdrop plate
        int plateHalfW = 76;
        int plateBg = (Math.round(fade * 175.0F) << 24) | 0x10131C;
        int plateAccent = (alpha << 24) | primary;
        gui.fill(cx - plateHalfW, cy + 24, cx + plateHalfW, cy + 54, plateBg);
        gui.fill(cx - plateHalfW, cy + 24, cx + plateHalfW, cy + 26, plateAccent);
        gui.fill(cx - plateHalfW, cy + 53, cx + plateHalfW, cy + 54, (Math.round(fade * 110.0F) << 24) | 0xFFFFFF);

        // Render the big, crisp unboxed RC Car icon popping out above the banner
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, fade);
        PoseStack pose = gui.pose();
        pose.pushPose();
        pose.translate(cx, cy - 2.0F + bob, 100.0F);
        pose.mulPose(Axis.ZP.rotationDegrees(tilt));
        pose.scale(elasticScale, elasticScale, 1.0F);
        gui.renderItem(carStack, -8, -8);
        pose.popPose();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        // Banner text: car name + rarity & top boost speed!
        String carName = carStack.getHoverName().getString();
        int nameW = font.width(carName);
        int nameCol = (alpha << 24) | 0xFFFFFF;
        gui.drawString(font, carName, cx - nameW / 2, cy + 30, nameCol, true);

        int topKmh = Math.round(variant.getMaxBoostSpeed() * 118.0F);
        String sub = "UNBOXED • " + variant.getRarityLabel().toUpperCase() + " • " + topKmh + " KM/H";
        int subW = font.width(sub);
        int subCol = (alpha << 24) | (variant == CarVariant.BUGATTI ? 0xFFD93D : primary);
        pose.pushPose();
        pose.translate(cx - (subW * 0.78F) / 2.0F, cy + 43.0F, 0.0F);
        pose.scale(0.78F, 0.78F, 1.0F);
        gui.drawString(font, sub, 0, 0, subCol, true);
        pose.popPose();
    }

    private static float elasticOut(float x) {
        if (x <= 0.0F) return 0.0F;
        if (x >= 1.0F) return 1.0F;
        double c4 = (2.0 * Math.PI) / 3.0;
        return (float) (Math.pow(2.0, -9.0 * x) * Math.sin((x * 10.0 - 0.75) * c4) + 1.0);
    }
}

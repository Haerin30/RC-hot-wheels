package com.rchotwheels.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.block.RcGlassCaseBlock;
import com.rchotwheels.block.RcGlassCaseBlockEntity;
import com.rchotwheels.entity.CarVariant;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Renders 3D RC Hot Wheels castings on the 2-tier glass collector shelf,
 * OR a sealed Mint-in-Box Carded Blister Pack inside the illuminated glass vitrine!
 */
public class RcGlassCaseRenderer implements BlockEntityRenderer<RcGlassCaseBlockEntity> {
    private static final ResourceLocation BLISTER_TEXTURE =
            RcHotWheelsMod.id("textures/entity/card_blister.png");

    private final RcCarModel carModel;
    private final CardedDisplayModel cardModel;
    private final CardedDisplayModel blisterModel;

    public RcGlassCaseRenderer(BlockEntityRendererProvider.Context context) {
        this.carModel = new RcCarModel(context.bakeLayer(RcCarModel.LAYER_LOCATION));
        this.cardModel = new CardedDisplayModel(context.bakeLayer(CardedDisplayModel.CARD_LAYER));
        this.blisterModel = new CardedDisplayModel(context.bakeLayer(CardedDisplayModel.BLISTER_LAYER));
    }

    @Override
    public void render(RcGlassCaseBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (be.isEmpty()) {
            return;
        }

        Direction facing = be.getBlockState().hasProperty(RcGlassCaseBlock.FACING)
                ? be.getBlockState().getValue(RcGlassCaseBlock.FACING)
                : Direction.NORTH;
        float facingYaw = facing.toYRot();

        // Mode 1: Sealed Mint-in-Box Carded Blister Pack centered inside the glass vitrine!
        if (be.hasCardedPack()) {
            CarVariant variant = RcGlassCaseBlockEntity.getVariantOf(be.getItem(0));
            if (variant == null) {
                return;
            }
            renderCardedInsideCase(variant, facingYaw, poseStack, bufferSource, packedLight);
            return;
        }

        // Mode 2: 2-Tier Glass Shelf with up to 2 loose 3D RC Hot Wheels castings!
        ItemStack bottomStack = be.getItem(0);
        if (!bottomStack.isEmpty()) {
            CarVariant variant = RcGlassCaseBlockEntity.getVariantOf(bottomStack);
            if (variant != null) {
                renderLooseCarOnShelf(variant, facingYaw, 0.16F, -22.0F, poseStack, bufferSource, packedLight);
            }
        }

        ItemStack topStack = be.getItem(1);
        if (!topStack.isEmpty()) {
            CarVariant variant = RcGlassCaseBlockEntity.getVariantOf(topStack);
            if (variant != null) {
                renderLooseCarOnShelf(variant, facingYaw, 0.585F, 20.0F, poseStack, bufferSource, packedLight);
            }
        }
    }

    private void renderLooseCarOnShelf(CarVariant variant, float facingYaw, float shelfY, float showroomAngle,
                                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.5F, shelfY, 0.5F);
        // Orient to face the front of the glass case, plus a sleek 3/4 showroom display angle!
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - facingYaw + 90.0F + showroomAngle));
        poseStack.scale(0.46F, 0.46F, 0.46F);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);

        this.carModel.setupStaticDisplayPose(variant);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(variant.getCarTexture()));
        this.carModel.renderToBuffer(poseStack, consumer, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    private void renderCardedInsideCase(CarVariant variant, float facingYaw,
                                        PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.165F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - facingYaw));
        poseStack.scale(0.76F, 0.76F, 0.76F);

        // Collector card + easel stand
        poseStack.pushPose();
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        this.cardModel.setShowStand(true);
        VertexConsumer cardConsumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(variant.getCardTexture()));
        this.cardModel.renderToBuffer(poseStack, cardConsumer, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        // 3D miniature car inside the blister
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.115F, -0.13F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
        poseStack.scale(0.31F, 0.31F, 0.31F);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        this.carModel.setupStaticDisplayPose(variant);
        VertexConsumer carConsumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(variant.getCarTexture()));
        this.carModel.renderToBuffer(poseStack, carConsumer, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        // Translucent plastic blister bubble
        poseStack.pushPose();
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        VertexConsumer blisterConsumer = bufferSource.getBuffer(RenderType.entityTranslucent(BLISTER_TEXTURE));
        this.blisterModel.renderToBuffer(poseStack, blisterConsumer, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        poseStack.popPose();
    }
}

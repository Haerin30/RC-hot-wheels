package com.rchotwheels.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.entity.CarVariant;
import com.rchotwheels.entity.CardedDisplayEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public class CardedDisplayRenderer extends EntityRenderer<CardedDisplayEntity> {
    private static final ResourceLocation BLISTER_TEXTURE =
            RcHotWheelsMod.id("textures/entity/card_blister.png");

    private final CardedDisplayModel cardModel;
    private final CardedDisplayModel blisterModel;
    private final RcCarModel miniCarModel;

    public CardedDisplayRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
        this.cardModel = new CardedDisplayModel(context.bakeLayer(CardedDisplayModel.CARD_LAYER));
        this.blisterModel = new CardedDisplayModel(context.bakeLayer(CardedDisplayModel.BLISTER_LAYER));
        this.miniCarModel = new RcCarModel(context.bakeLayer(RcCarModel.LAYER_LOCATION));
    }

    @Override
    public void render(CardedDisplayEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        CarVariant variant = entity.getVariant();
        float facingYaw = entity.getFacing().toYRot();

        poseStack.pushPose();
        // Face outward from the wall or toward the viewer on a shelf
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - facingYaw));

        // 1. Render the cardboard collector backing card (+ easel stand if standing on a shelf)
        poseStack.pushPose();
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        this.cardModel.setShowStand(!entity.isWallMounted());
        VertexConsumer cardConsumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(variant.getCardTexture()));
        this.cardModel.renderToBuffer(poseStack, cardConsumer, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        // 2. Render the actual 3D miniature RC car casting sideways inside the blister cradle!
        poseStack.pushPose();
        // Centered inside the front blister dome (blister spans z: -0.231..-0.031, y: 0.088..0.375)
        poseStack.translate(0.0F, 0.115F, -0.13F);
        // Classic Hot Wheels side-profile orientation (facing right across the card)
        poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
        poseStack.scale(0.31F, 0.31F, 0.31F);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);

        this.miniCarModel.setupStaticDisplayPose(variant);
        VertexConsumer carConsumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(variant.getCarTexture()));
        this.miniCarModel.renderToBuffer(poseStack, carConsumer, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        // 3. Render the translucent glossy clear-plastic blister bubble over the car!
        poseStack.pushPose();
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        VertexConsumer blisterConsumer = bufferSource.getBuffer(RenderType.entityTranslucent(BLISTER_TEXTURE));
        this.blisterModel.renderToBuffer(poseStack, blisterConsumer, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(CardedDisplayEntity entity) {
        return entity.getVariant().getCardTexture();
    }
}

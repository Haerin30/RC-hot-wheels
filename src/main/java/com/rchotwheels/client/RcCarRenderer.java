package com.rchotwheels.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.entity.RcCarEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class RcCarRenderer extends EntityRenderer<RcCarEntity> {
    private static final ResourceLocation TEXTURE = RcHotWheelsMod.id("textures/entity/rc_car.png");

    private final RcCarModel model;

    public RcCarRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.42F;
        this.model = new RcCarModel(context.bakeLayer(RcCarModel.LAYER_LOCATION));
    }

    @Override
    public void render(RcCarEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();

        float yaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        float driftVisual = Mth.lerp(partialTick, entity.prevDriftAngle, entity.getSyncedDriftAngle());

        // Apply heading + arcade drift slip angle + jump pitch
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - (yaw + driftVisual)));
        poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));

        // Standard entity model coordinate transform (model Y=24 sits flush on ground)
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);

        float ageInTicks = entity.tickCount + partialTick;
        this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);

        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        this.model.renderToBuffer(poseStack, consumer, packedLight, OverlayTexture.NO_OVERLAY);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(RcCarEntity entity) {
        return TEXTURE;
    }
}

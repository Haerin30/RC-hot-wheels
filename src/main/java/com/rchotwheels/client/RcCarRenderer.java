package com.rchotwheels.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.rchotwheels.entity.RcCarEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

public class RcCarRenderer extends EntityRenderer<RcCarEntity> {
    private final RcCarModel model;

    public RcCarRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.42F;
        this.model = new RcCarModel(context.bakeLayer(RcCarModel.LAYER_LOCATION));
    }

    @Override
    public boolean shouldRender(RcCarEntity entity, Frustum camera, double camX, double camY, double camZ) {
        // Never cull RC cars at long range across large arenas!
        return true;
    }

    @Override
    public void render(RcCarEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();

        float yaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        float driftVisual = Mth.lerp(partialTick, entity.prevDriftAngle, entity.getSyncedDriftAngle());

        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - (yaw + driftVisual)));
        poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));

        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);

        float ageInTicks = entity.tickCount + partialTick;
        this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);

        ResourceLocation texture = getTextureLocation(entity);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(texture));
        this.model.renderToBuffer(poseStack, consumer, packedLight, OverlayTexture.NO_OVERLAY);

        poseStack.popPose();

        // Render a subtle, crisp distance beacon tag above your paired car when watching from far away (>28m)!
        renderLongRangeMarker(entity, poseStack, bufferSource);

        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private void renderLongRangeMarker(RcCarEntity entity, PoseStack poseStack, MultiBufferSource bufferSource) {
        if (RcClientController.getActiveCar() != entity || RcClientController.isRcCameraEnabled()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        double dist = entity.distanceTo(mc.player);
        if (dist < 28.0) {
            return;
        }

        // Scale slightly with distance so the marker stays readable across massive stadiums
        float scale = (float) Mth.clamp(0.025 + dist * 0.00055, 0.03, 0.14);
        String label = "\u25BC " + Math.round(dist) + "m";
        int color = 0xFF000000 | entity.getVariant().getPrimaryColor();

        poseStack.pushPose();
        poseStack.translate(0.0D, 0.85D + Math.min(dist * 0.015D, 2.2D), 0.0D);
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        poseStack.scale(scale, -scale, scale);

        Font font = this.getFont();
        Matrix4f matrix = poseStack.last().pose();
        float x = -font.width(label) / 2.0F;
        font.drawInBatch(label, x, 0.0F, color, false, matrix, bufferSource, Font.DisplayMode.SEE_THROUGH, 0x66000000, LightTexture.FULL_BRIGHT);
        font.drawInBatch(label, x, 0.0F, 0xFFFFFFFF, false, matrix, bufferSource, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(RcCarEntity entity) {
        return entity.getVariant().getCarTexture();
    }
}

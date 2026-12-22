package com.rchotwheels.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.rchotwheels.entity.RcShellEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * Renders glowing fiery Tank AP Shells and bright yellow SPAA AA Tracer Bolts!
 */
public class RcShellRenderer extends EntityRenderer<RcShellEntity> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    public RcShellRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(RcShellEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        float r = entity.isSpaaRound() ? 0.11F : 0.17F;
        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        Matrix4f mat = poseStack.last().pose();

        int cr = 255;
        int cg = entity.isSpaaRound() ? 240 : 140;
        int cb = entity.isSpaaRound() ? 70 : 25;

        vc.addVertex(mat, -r, -r, 0).setColor(cr, cg, cb, 255).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat,  r, -r, 0).setColor(cr, cg, cb, 255).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat,  r,  r, 0).setColor(255, 255, 220, 255).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(mat, -r,  r, 0).setColor(255, 255, 220, 255).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(RcShellEntity entity) {
        return WHITE;
    }
}

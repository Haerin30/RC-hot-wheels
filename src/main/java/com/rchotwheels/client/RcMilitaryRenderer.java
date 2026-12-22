package com.rchotwheels.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.rchotwheels.entity.RcMilitaryEntity;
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

public class RcMilitaryRenderer extends EntityRenderer<RcMilitaryEntity> {
    private final RcMilitaryModel model;

    public RcMilitaryRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.50F;
        this.model = new RcMilitaryModel(context.bakeLayer(RcMilitaryModel.LAYER_LOCATION));
    }

    @Override
    public boolean shouldRender(RcMilitaryEntity entity, Frustum camera, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void render(RcMilitaryEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();

        float yaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);

        this.model.setupAnim(entity, 0.0F, 0.0F, entity.tickCount + partialTick, 0.0F, 0.0F);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity)));
        int tint = entity.isKnockedOut() ? 0xFF606060 : 0xFFFFFFFF;
        this.model.renderToBuffer(poseStack, consumer, packedLight, OverlayTexture.NO_OVERLAY, tint);
        poseStack.popPose();

        // Floating 4-Lives Armor Bar ("♥♥♥♥" or "KO") above every RC Tank & SPAA!
        renderLivesBadge(entity, poseStack, bufferSource);

        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private void renderLivesBadge(RcMilitaryEntity entity, PoseStack poseStack, MultiBufferSource bufferSource) {
        int lives = entity.getLivesRemaining();
        StringBuilder sb = new StringBuilder();
        if (lives <= 0) {
            sb.append("KO!");
        } else {
            for (int i = 0; i < RcMilitaryEntity.MAX_LIVES; i++) {
                sb.append(i < lives ? "\u2665" : "\u2661");
            }
        }
        String text = sb.toString();
        int col = lives <= 0 ? 0xFFFF4444 : (lives == 1 ? 0xFFFF8822 : (lives == 2 ? 0xFFFFDD33 : 0xFF4CFF55));

        poseStack.pushPose();
        poseStack.translate(0.0D, 0.95D, 0.0D);
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        poseStack.scale(0.025F, -0.025F, 0.025F);
        Font font = this.getFont();
        Matrix4f mat = poseStack.last().pose();
        float x = -font.width(text) / 2.0F;
        font.drawInBatch(text, x, 0.0F, col, false, mat, bufferSource, Font.DisplayMode.NORMAL, 0x80000000, LightTexture.FULL_BRIGHT);
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(RcMilitaryEntity entity) {
        return entity.getVariant().getTexture();
    }
}

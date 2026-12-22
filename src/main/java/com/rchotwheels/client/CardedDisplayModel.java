package com.rchotwheels.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.rchotwheels.RcHotWheelsMod;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;

/**
 * 3D Hot Wheels Collector Backing Card + Translucent Plastic Blister Shell + Shelf Easel Stand!
 */
public class CardedDisplayModel extends Model {
    public static final ModelLayerLocation CARD_LAYER =
            new ModelLayerLocation(RcHotWheelsMod.id("carded_display"), "card");
    public static final ModelLayerLocation BLISTER_LAYER =
            new ModelLayerLocation(RcHotWheelsMod.id("carded_display"), "blister");

    private final ModelPart root;
    private final ModelPart stand;

    public CardedDisplayModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.root = root;
        this.stand = root.hasChild("stand") ? root.getChild("stand") : null;
    }

    /**
     * Collector cardboard card (10 wide x 14 tall x 1 thick) + optional rear shelf stand.
     * Ground / bottom of card is at Y = 24.0; card faces -Z in model space (world forward).
     */
    public static LayerDefinition createCardLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Main collector backing card (10 x 14 x 1) -> UV (0, 0), size 22x15
        root.addOrReplaceChild("card",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5.0F, 10.0F, -0.5F, 10.0F, 14.0F, 1.0F, CubeDeformation.NONE),
                PartPose.ZERO
        );

        // Optional rear shelf stand prop (shown only when standing on top of a shelf/block)
        root.addOrReplaceChild("stand",
                CubeListBuilder.create()
                        .texOffs(24, 0).addBox(-3.5F, 22.8F, -2.0F, 7.0F, 1.2F, 4.5F, CubeDeformation.NONE)
                        .texOffs(24, 8).addBox(-1.5F, 15.5F, 0.5F, 3.0F, 8.0F, 1.0F, CubeDeformation.NONE),
                PartPose.ZERO
        );

        return LayerDefinition.create(mesh, 64, 32);
    }

    /**
     * Translucent clear plastic Hot Wheels blister bubble sealed over the miniature 3D car!
     */
    public static LayerDefinition createBlisterLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Clear plastic blister dome (8.6 wide x 4.6 tall x 3.2 deep) sitting on the lower front of the card
        root.addOrReplaceChild("blister",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.3F, 18.0F, -3.7F, 8.6F, 4.6F, 3.2F, CubeDeformation.NONE),
                PartPose.ZERO
        );

        return LayerDefinition.create(mesh, 32, 16);
    }

    public void setShowStand(boolean showStand) {
        if (this.stand != null) {
            this.stand.visible = showStand;
        }
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}

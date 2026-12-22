package com.rchotwheels.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.entity.RcCarEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

public class RcCarModel extends EntityModel<RcCarEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(RcHotWheelsMod.id("rc_car"), "main");

    private final ModelPart root;
    private final ModelPart chassis;
    private final ModelPart frontLeftWheel;
    private final ModelPart frontRightWheel;
    private final ModelPart rearLeftWheel;
    private final ModelPart rearRightWheel;
    private final ModelPart antenna;

    public RcCarModel(ModelPart root) {
        this.root = root;
        this.chassis = root.getChild("chassis");
        this.frontLeftWheel = root.getChild("front_left_wheel");
        this.frontRightWheel = root.getChild("front_right_wheel");
        this.rearLeftWheel = root.getChild("rear_left_wheel");
        this.rearRightWheel = root.getChild("rear_right_wheel");
        this.antenna = this.chassis.getChild("antenna");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot();

        // Main chassis (ground = Y 24.0; forward = -Z; rear = +Z)
        PartDefinition chassis = part.addOrReplaceChild("chassis",
                CubeListBuilder.create()
                        // Lower sleek body (9 x 3 x 15) -> UV (0, 0), size 48x18
                        .texOffs(0, 0).addBox(-4.5F, 19.5F, -7.5F, 9.0F, 3.0F, 15.0F, CubeDeformation.NONE)
                        // Tapered nose & hood (8 x 2 x 4) -> UV (0, 18), size 24x6
                        .texOffs(0, 18).addBox(-4.0F, 19.0F, -8.5F, 8.0F, 2.0F, 4.0F, CubeDeformation.NONE)
                        // Front carbon splitter (10 x 1 x 2) -> UV (24, 18), size 24x3
                        .texOffs(24, 18).addBox(-5.0F, 21.5F, -9.2F, 10.0F, 1.0F, 2.0F, CubeDeformation.NONE)
                        // Sporty tinted cabin canopy (7 x 3 x 7) -> UV (0, 24), size 28x10
                        .texOffs(0, 24).addBox(-3.5F, 16.8F, -2.6F, 7.0F, 3.0F, 7.0F, CubeDeformation.NONE)
                        // Muscular rear deck (9 x 2 x 4) -> UV (28, 24), size 26x6
                        .texOffs(28, 24).addBox(-4.5F, 18.6F, 4.0F, 9.0F, 2.0F, 4.0F, CubeDeformation.NONE)
                        // Raised Hot Wheels racing wing (11 x 1 x 3) -> UV (0, 34), size 28x4
                        .texOffs(0, 34).addBox(-5.5F, 15.4F, 5.4F, 11.0F, 1.0F, 3.0F, CubeDeformation.NONE)
                        // Supercharger hood intake scoop (3 x 1 x 3) -> UV (28, 34), size 12x4
                        .texOffs(28, 34).addBox(-1.5F, 18.2F, -6.2F, 3.0F, 1.0F, 3.0F, CubeDeformation.NONE)
                        // Dual spoiler struts (1 x 3 x 1) -> UV (40, 34), size 4x4
                        .texOffs(40, 34).addBox(-3.6F, 16.2F, 6.2F, 1.0F, 3.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(2.6F, 16.2F, 6.2F, 1.0F, 3.0F, 1.0F, CubeDeformation.NONE)
                        // Twin rear chrome exhaust pipes (2 x 2 x 2) -> UV (44, 34), size 8x4
                        .texOffs(44, 34).addBox(-2.8F, 20.6F, 6.8F, 2.0F, 2.0F, 2.0F, new CubeDeformation(-0.2F))
                        .texOffs(44, 34).addBox(0.8F, 20.6F, 6.8F, 2.0F, 2.0F, 2.0F, new CubeDeformation(-0.2F)),
                PartPose.ZERO
        );

        // Flexible whip RC antenna mounted on the rear deck
        chassis.addOrReplaceChild("antenna",
                CubeListBuilder.create()
                        // Slender metallic mast (1 x 7 x 1, slimmed) -> UV (32, 40), size 4x8
                        .texOffs(32, 40).addBox(-0.5F, -7.0F, -0.5F, 1.0F, 7.0F, 1.0F, new CubeDeformation(-0.25F))
                        // Bright neon orange/red RC antenna ball (2 x 2 x 2, slimmed) -> UV (38, 40), size 8x4
                        .texOffs(38, 40).addBox(-1.0F, -8.5F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(-0.3F)),
                PartPose.offset(2.4F, 18.7F, 4.6F)
        );

        // Front wheels (2 x 4 x 4) -> UV (0, 40), size 12x8
        CubeListBuilder frontWheelCube = CubeListBuilder.create()
                .texOffs(0, 40).addBox(-1.0F, -2.0F, -2.0F, 2.0F, 4.0F, 4.0F, CubeDeformation.NONE);
        part.addOrReplaceChild("front_left_wheel", frontWheelCube, PartPose.offset(4.8F, 22.0F, -5.0F));
        part.addOrReplaceChild("front_right_wheel", frontWheelCube, PartPose.offset(-4.8F, 22.0F, -5.0F));

        // Wider, meatier Hot Wheels rear wheels (3 x 5 x 5) -> UV (14, 40), size 16x10
        CubeListBuilder rearWheelCube = CubeListBuilder.create()
                .texOffs(14, 40).addBox(-1.5F, -2.5F, -2.5F, 3.0F, 5.0F, 5.0F, CubeDeformation.NONE);
        part.addOrReplaceChild("rear_left_wheel", rearWheelCube, PartPose.offset(4.9F, 21.5F, 4.6F));
        part.addOrReplaceChild("rear_right_wheel", rearWheelCube, PartPose.offset(-4.9F, 21.5F, 4.6F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(RcCarEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float partialTick = ageInTicks - entity.tickCount;

        float wheelSpin = Mth.lerp(partialTick, entity.prevWheelSpin, entity.wheelSpin);
        float steerRad = Mth.lerp(partialTick, entity.prevSteerAngle, entity.getSyncedSteerAngle()) * Mth.DEG_TO_RAD;
        float driftAngle = Mth.lerp(partialTick, entity.prevDriftAngle, entity.getSyncedDriftAngle());

        // Spin all 4 wheels
        this.frontLeftWheel.xRot = wheelSpin;
        this.frontRightWheel.xRot = wheelSpin;
        this.rearLeftWheel.xRot = wheelSpin * 0.85F; // larger radius rear wheels spin slightly slower
        this.rearRightWheel.xRot = wheelSpin * 0.85F;

        // Steer front wheels dynamically
        this.frontLeftWheel.yRot = steerRad;
        this.frontRightWheel.yRot = steerRad;

        // Subtle chassis suspension roll during cornering/drifting
        this.chassis.zRot = Mth.clamp(-driftAngle * 0.0045F - steerRad * 0.06F, -0.14F, 0.14F);
        // Subtle boost vibration
        if (entity.isBoosting()) {
            this.chassis.y = Mth.sin(ageInTicks * 2.5F) * 0.14F;
        } else {
            this.chassis.y = 0.0F;
        }

        // Dynamic flexible RC antenna whip sway
        this.antenna.xRot = Mth.lerp(partialTick, entity.prevAntennaPitch, entity.antennaPitch);
        this.antenna.zRot = Mth.lerp(partialTick, entity.prevAntennaRoll, entity.antennaRoll);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}

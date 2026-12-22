package com.rchotwheels.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.entity.CarVariant;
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

import java.util.EnumMap;
import java.util.Map;

public class RcCarModel extends EntityModel<RcCarEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(RcHotWheelsMod.id("rc_car"), "main");

    private final ModelPart root;
    private final ModelPart chassis;
    private final Map<CarVariant, ModelPart> bodyGroups = new EnumMap<>(CarVariant.class);
    private final ModelPart frontLeftWheel;
    private final ModelPart frontRightWheel;
    private final ModelPart rearLeftWheel;
    private final ModelPart rearRightWheel;
    private final ModelPart antenna;

    public RcCarModel(ModelPart root) {
        this.root = root;
        this.chassis = root.getChild("chassis");
        for (CarVariant variant : CarVariant.values()) {
            this.bodyGroups.put(variant, this.chassis.getChild("body_" + variant.getId()));
        }
        this.frontLeftWheel = root.getChild("front_left_wheel");
        this.frontRightWheel = root.getChild("front_right_wheel");
        this.rearLeftWheel = root.getChild("rear_left_wheel");
        this.rearRightWheel = root.getChild("rear_right_wheel");
        this.antenna = this.chassis.getChild("antenna");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot();

        PartDefinition chassis = part.addOrReplaceChild("chassis", CubeListBuilder.create(), PartPose.ZERO);

        // 1. FLAME RUNNER (Classic Hot Wheels muscle coupe + supercharger scoop)
        chassis.addOrReplaceChild("body_flame_runner",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.5F, 19.5F, -7.5F, 9.0F, 3.0F, 15.0F, CubeDeformation.NONE)
                        .texOffs(0, 18).addBox(-4.0F, 19.0F, -8.5F, 8.0F, 2.0F, 4.0F, CubeDeformation.NONE)
                        .texOffs(24, 18).addBox(-5.0F, 21.5F, -9.2F, 10.0F, 1.0F, 2.0F, CubeDeformation.NONE)
                        .texOffs(0, 24).addBox(-3.5F, 16.8F, -2.6F, 7.0F, 3.0F, 7.0F, CubeDeformation.NONE)
                        .texOffs(28, 24).addBox(-4.5F, 18.6F, 4.0F, 9.0F, 2.0F, 4.0F, CubeDeformation.NONE)
                        .texOffs(0, 34).addBox(-5.5F, 15.4F, 5.4F, 11.0F, 1.0F, 3.0F, CubeDeformation.NONE)
                        .texOffs(28, 34).addBox(-1.5F, 18.2F, -6.2F, 3.0F, 1.0F, 3.0F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(-3.6F, 16.2F, 6.2F, 1.0F, 3.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(2.6F, 16.2F, 6.2F, 1.0F, 3.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(44, 34).addBox(-2.8F, 20.6F, 6.8F, 2.0F, 2.0F, 2.0F, new CubeDeformation(-0.2F))
                        .texOffs(44, 34).addBox(0.8F, 20.6F, 6.8F, 2.0F, 2.0F, 2.0F, new CubeDeformation(-0.2F)),
                PartPose.ZERO
        );

        // 2. MCLAREN P1 (Sculpted low hypercar, teardrop cockpit dome, side intakes, active raised wing)
        chassis.addOrReplaceChild("body_mclaren",
                CubeListBuilder.create()
                        // Low sculpted monocoque + wide fenders
                        .texOffs(0, 0).addBox(-4.5F, 20.0F, -7.8F, 9.0F, 2.5F, 15.0F, CubeDeformation.NONE)
                        // Sleek low curved McLaren nose
                        .texOffs(0, 18).addBox(-4.0F, 19.6F, -9.2F, 8.0F, 2.0F, 4.0F, CubeDeformation.NONE)
                        // Wide front carbon aero splitter
                        .texOffs(24, 18).addBox(-5.0F, 21.6F, -9.8F, 10.0F, 1.0F, 2.0F, CubeDeformation.NONE)
                        // Teardrop glass dome cockpit (sleeker, centered forward)
                        .texOffs(0, 24).addBox(-3.2F, 17.2F, -3.5F, 6.4F, 2.8F, 6.8F, CubeDeformation.NONE)
                        // Sculpted rear engine haunches
                        .texOffs(28, 24).addBox(-4.5F, 19.0F, 3.2F, 9.0F, 2.0F, 4.4F, CubeDeformation.NONE)
                        // Roof snorkel air intake
                        .texOffs(28, 34).addBox(-1.2F, 16.8F, 1.0F, 2.4F, 1.0F, 3.0F, CubeDeformation.NONE)
                        // Active rear P1 aero wing (swept back on twin center struts)
                        .texOffs(0, 34).addBox(-5.0F, 16.6F, 5.8F, 10.0F, 0.9F, 2.8F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(-2.0F, 17.3F, 6.2F, 0.9F, 2.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(1.1F, 17.3F, 6.2F, 0.9F, 2.0F, 1.0F, CubeDeformation.NONE)
                        // Iconic center rear exhaust exit
                        .texOffs(44, 34).addBox(-1.2F, 20.4F, 6.8F, 2.4F, 1.8F, 1.8F, new CubeDeformation(-0.15F)),
                PartPose.ZERO
        );

        // 3. PORSCHE 911 GT3 (Sloped fastback silhouette, prominent front fenders, tall swan-neck GT wing)
        chassis.addOrReplaceChild("body_porsche_gt",
                CubeListBuilder.create()
                        // Compact 911 body
                        .texOffs(0, 0).addBox(-4.4F, 19.6F, -7.2F, 8.8F, 2.8F, 14.4F, CubeDeformation.NONE)
                        // Rounded sloped Porsche nose & frog-eye fenders
                        .texOffs(0, 18).addBox(-4.2F, 19.2F, -8.3F, 8.4F, 2.2F, 3.8F, CubeDeformation.NONE)
                        .texOffs(24, 18).addBox(-4.8F, 21.6F, -8.8F, 9.6F, 1.0F, 2.0F, CubeDeformation.NONE)
                        // Classic curved 911 cabin + fastback slope
                        .texOffs(0, 24).addBox(-3.5F, 16.6F, -2.4F, 7.0F, 3.0F, 6.4F, CubeDeformation.NONE)
                        .texOffs(28, 24).addBox(-3.8F, 18.0F, 3.2F, 7.6F, 2.0F, 3.8F, CubeDeformation.NONE)
                        // Tall GT3 RS swan-neck wing
                        .texOffs(0, 34).addBox(-5.2F, 15.0F, 5.2F, 10.4F, 0.9F, 2.6F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(-2.6F, 15.8F, 5.8F, 0.8F, 3.2F, 1.0F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(1.8F, 15.8F, 5.8F, 0.8F, 3.2F, 1.0F, CubeDeformation.NONE)
                        // Twin center GT3 exhausts
                        .texOffs(44, 34).addBox(-1.9F, 20.8F, 6.5F, 1.7F, 1.7F, 1.8F, new CubeDeformation(-0.2F))
                        .texOffs(44, 34).addBox(0.2F, 20.8F, 6.5F, 1.7F, 1.7F, 1.8F, new CubeDeformation(-0.2F)),
                PartPose.ZERO
        );

        // 4. LAMBORGHINI AVENTADOR (Razor-low aggressive wedge, wide intakes, louvered rear deck, wide GT wing)
        chassis.addOrReplaceChild("body_lamborghini",
                CubeListBuilder.create()
                        // Wide low-slung wedge chassis
                        .texOffs(0, 0).addBox(-4.8F, 20.1F, -7.8F, 9.6F, 2.4F, 15.4F, CubeDeformation.NONE)
                        // Razor-sharp pointed wedge nose
                        .texOffs(0, 18).addBox(-4.2F, 20.2F, -9.8F, 8.4F, 1.8F, 4.0F, CubeDeformation.NONE)
                        // Aggressive angular front chin splitter
                        .texOffs(24, 18).addBox(-5.2F, 21.6F, -10.3F, 10.4F, 1.0F, 2.0F, CubeDeformation.NONE)
                        // Low angular stealth fighter canopy
                        .texOffs(0, 24).addBox(-3.6F, 17.8F, -3.6F, 7.2F, 2.4F, 7.0F, CubeDeformation.NONE)
                        // Wide louvered rear engine cover
                        .texOffs(28, 24).addBox(-4.6F, 19.0F, 3.0F, 9.2F, 1.8F, 4.6F, CubeDeformation.NONE)
                        // Wide low-profile Lamborghini SVJ rear wing
                        .texOffs(0, 34).addBox(-5.8F, 16.4F, 5.8F, 11.6F, 0.9F, 2.6F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(-4.4F, 17.1F, 6.2F, 0.9F, 2.6F, 1.0F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(3.5F, 17.1F, 6.2F, 0.9F, 2.6F, 1.0F, CubeDeformation.NONE)
                        // Center quad-style Aventador exhaust cluster
                        .texOffs(44, 34).addBox(-2.2F, 20.6F, 6.9F, 2.0F, 1.8F, 1.8F, new CubeDeformation(-0.15F))
                        .texOffs(44, 34).addBox(0.2F, 20.6F, 6.9F, 2.0F, 1.8F, 1.8F, new CubeDeformation(-0.15F)),
                PartPose.ZERO
        );

        // 5. FORMULA 1 RACER (Open-wheel narrow fuselage, long nosecone, wide front wing, Halo + airbox, tall F1 rear wing!)
        chassis.addOrReplaceChild("body_f1_racer",
                CubeListBuilder.create()
                        // Narrow central F1 monocoque + sculpted mid sidepods (leaves all 4 wheels open-wheel exposed!)
                        .texOffs(0, 0).addBox(-2.2F, 19.8F, -8.5F, 4.4F, 2.6F, 16.0F, CubeDeformation.NONE)
                        // Sculpted sidepods between front & rear wheels
                        .texOffs(28, 24).addBox(-4.2F, 20.0F, -2.4F, 8.4F, 2.4F, 5.8F, CubeDeformation.NONE)
                        // Long tapered F1 nosecone
                        .texOffs(0, 18).addBox(-1.4F, 20.5F, -11.4F, 2.8F, 1.5F, 4.0F, CubeDeformation.NONE)
                        // Wide Formula 1 multi-plane front aero wing + endplates
                        .texOffs(24, 18).addBox(-5.8F, 21.4F, -11.6F, 11.6F, 0.9F, 2.4F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(-5.9F, 20.4F, -11.6F, 0.7F, 1.8F, 2.4F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(5.2F, 20.4F, -11.6F, 0.7F, 1.8F, 2.4F, CubeDeformation.NONE)
                        // Driver helmet / open cockpit + overhead airbox roll-hoop
                        .texOffs(0, 24).addBox(-1.6F, 17.6F, -0.6F, 3.2F, 2.2F, 3.6F, CubeDeformation.NONE)
                        .texOffs(28, 34).addBox(-1.3F, 16.8F, 1.2F, 2.6F, 2.8F, 3.8F, CubeDeformation.NONE)
                        // Tall narrow high-downforce F1 rear wing + endplates
                        .texOffs(0, 34).addBox(-4.2F, 15.2F, 6.2F, 8.4F, 1.2F, 2.4F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(-4.4F, 15.0F, 6.0F, 0.7F, 4.4F, 2.6F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(3.7F, 15.0F, 6.0F, 0.7F, 4.4F, 2.6F, CubeDeformation.NONE)
                        // Rear center rain light & F1 exhaust
                        .texOffs(44, 34).addBox(-1.0F, 20.4F, 7.0F, 2.0F, 1.8F, 1.8F, new CubeDeformation(-0.2F)),
                PartPose.ZERO
        );

        // 6. BUGATTI CHIRON (Broad sculpted hypercar, horseshoe front nose, C-curve profile, sleek rear wing, quad exhaust)
        chassis.addOrReplaceChild("body_bugatti",
                CubeListBuilder.create()
                        // Broad muscular hypercar body
                        .texOffs(0, 0).addBox(-4.8F, 19.4F, -7.8F, 9.6F, 3.0F, 15.6F, CubeDeformation.NONE)
                        // Iconic curved horseshoe front nose
                        .texOffs(0, 18).addBox(-4.2F, 19.3F, -9.2F, 8.4F, 2.4F, 4.0F, CubeDeformation.NONE)
                        .texOffs(24, 18).addBox(-5.0F, 21.6F, -9.5F, 10.0F, 1.0F, 2.0F, CubeDeformation.NONE)
                        // Sleek low-roof Bugatti cabin with center spine
                        .texOffs(0, 24).addBox(-3.6F, 16.9F, -2.8F, 7.2F, 2.8F, 7.4F, CubeDeformation.NONE)
                        // Broad W16 engine rear deck
                        .texOffs(28, 24).addBox(-4.6F, 18.6F, 3.8F, 9.2F, 2.0F, 4.2F, CubeDeformation.NONE)
                        // Center dorsal fin spine
                        .texOffs(28, 34).addBox(-0.6F, 16.6F, -1.5F, 1.2F, 1.8F, 8.0F, CubeDeformation.NONE)
                        // Sleek active rear Chiron airbrake wing
                        .texOffs(0, 34).addBox(-4.8F, 17.2F, 6.0F, 9.6F, 0.8F, 2.4F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(-2.8F, 17.8F, 6.4F, 0.8F, 1.4F, 0.9F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(2.0F, 17.8F, 6.4F, 0.8F, 1.4F, 0.9F, CubeDeformation.NONE)
                        // Quad titanium exhausts
                        .texOffs(44, 34).addBox(-3.2F, 20.6F, 7.0F, 2.2F, 1.8F, 1.8F, new CubeDeformation(-0.15F))
                        .texOffs(44, 34).addBox(1.0F, 20.6F, 7.0F, 2.2F, 1.8F, 1.8F, new CubeDeformation(-0.15F)),
                PartPose.ZERO
        );

        // Shared flexible whip RC antenna
        chassis.addOrReplaceChild("antenna",
                CubeListBuilder.create()
                        .texOffs(32, 40).addBox(-0.5F, -7.0F, -0.5F, 1.0F, 7.0F, 1.0F, new CubeDeformation(-0.25F))
                        .texOffs(38, 40).addBox(-1.0F, -8.5F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(-0.3F)),
                PartPose.offset(2.0F, 18.7F, 4.6F)
        );

        // Front wheels (2 x 4 x 4)
        CubeListBuilder frontWheelCube = CubeListBuilder.create()
                .texOffs(0, 40).addBox(-1.0F, -2.0F, -2.0F, 2.0F, 4.0F, 4.0F, CubeDeformation.NONE);
        part.addOrReplaceChild("front_left_wheel", frontWheelCube, PartPose.offset(4.9F, 22.0F, -5.2F));
        part.addOrReplaceChild("front_right_wheel", frontWheelCube, PartPose.offset(-4.9F, 22.0F, -5.2F));

        // Wider Hot Wheels rear wheels (3 x 5 x 5)
        CubeListBuilder rearWheelCube = CubeListBuilder.create()
                .texOffs(14, 40).addBox(-1.5F, -2.5F, -2.5F, 3.0F, 5.0F, 5.0F, CubeDeformation.NONE);
        part.addOrReplaceChild("rear_left_wheel", rearWheelCube, PartPose.offset(5.1F, 21.5F, 4.6F));
        part.addOrReplaceChild("rear_right_wheel", rearWheelCube, PartPose.offset(-5.1F, 21.5F, 4.6F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    public void setVariant(CarVariant variant, boolean showAntenna) {
        for (Map.Entry<CarVariant, ModelPart> entry : this.bodyGroups.entrySet()) {
            entry.getValue().visible = (entry.getKey() == variant);
        }
        this.antenna.visible = showAntenna;

        // Slightly widen wheel stance for open-wheel F1 Racer!
        float frontX = variant == CarVariant.F1_RACER ? 5.2F : 4.9F;
        float frontZ = variant == CarVariant.F1_RACER ? -6.4F : -5.2F;
        float rearX = variant == CarVariant.F1_RACER ? 5.3F : 5.1F;
        this.frontLeftWheel.x = frontX;
        this.frontRightWheel.x = -frontX;
        this.frontLeftWheel.z = frontZ;
        this.frontRightWheel.z = frontZ;
        this.rearLeftWheel.x = rearX;
        this.rearRightWheel.x = -rearX;
    }

    public void setupStaticDisplayPose(CarVariant variant) {
        setVariant(variant, false);
        this.frontLeftWheel.xRot = 0.0F;
        this.frontRightWheel.xRot = 0.0F;
        this.rearLeftWheel.xRot = 0.0F;
        this.rearRightWheel.xRot = 0.0F;
        this.frontLeftWheel.yRot = 0.0F;
        this.frontRightWheel.yRot = 0.0F;
        this.chassis.zRot = 0.0F;
        this.chassis.y = 0.0F;
        this.antenna.xRot = 0.0F;
        this.antenna.zRot = 0.0F;
    }

    @Override
    public void setupAnim(RcCarEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        setVariant(entity.getVariant(), true);

        float partialTick = ageInTicks - entity.tickCount;

        float wheelSpin = Mth.lerp(partialTick, entity.prevWheelSpin, entity.wheelSpin);
        float steerRad = Mth.lerp(partialTick, entity.prevSteerAngle, entity.getSyncedSteerAngle()) * Mth.DEG_TO_RAD;
        float driftAngle = Mth.lerp(partialTick, entity.prevDriftAngle, entity.getSyncedDriftAngle());

        this.frontLeftWheel.xRot = wheelSpin;
        this.frontRightWheel.xRot = wheelSpin;
        this.rearLeftWheel.xRot = wheelSpin * 0.85F;
        this.rearRightWheel.xRot = wheelSpin * 0.85F;

        this.frontLeftWheel.yRot = steerRad;
        this.frontRightWheel.yRot = steerRad;

        this.chassis.zRot = Mth.clamp(-driftAngle * 0.0045F - steerRad * 0.06F, -0.14F, 0.14F);
        if (entity.isBoosting()) {
            this.chassis.y = Mth.sin(ageInTicks * 2.5F) * 0.14F;
        } else {
            this.chassis.y = 0.0F;
        }

        this.antenna.xRot = Mth.lerp(partialTick, entity.prevAntennaPitch, entity.antennaPitch);
        this.antenna.zRot = Mth.lerp(partialTick, entity.prevAntennaRoll, entity.antennaRoll);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}

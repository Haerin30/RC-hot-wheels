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
    private final Map<CarVariant.BodyStyle, ModelPart> bodyGroups = new EnumMap<>(CarVariant.BodyStyle.class);
    private final ModelPart frontLeftWheel;
    private final ModelPart frontRightWheel;
    private final ModelPart rearLeftWheel;
    private final ModelPart rearRightWheel;
    private final ModelPart antenna;

    public RcCarModel(ModelPart root) {
        this.root = root;
        this.chassis = root.getChild("chassis");
        for (CarVariant.BodyStyle style : CarVariant.BodyStyle.values()) {
            this.bodyGroups.put(style, this.chassis.getChild(style.getPartName()));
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

        // 1. MUSCLE (Flame Runner, Mustang GT, Camaro SS, Dodge Challenger Hellcat)
        chassis.addOrReplaceChild(CarVariant.BodyStyle.MUSCLE.getPartName(),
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

        // 2. HYPERCAR (McLaren P1, Ford GT, Corvette Z06, Koenigsegg Jesko)
        chassis.addOrReplaceChild(CarVariant.BodyStyle.HYPERCAR.getPartName(),
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.5F, 20.0F, -7.8F, 9.0F, 2.5F, 15.0F, CubeDeformation.NONE)
                        .texOffs(0, 18).addBox(-4.0F, 19.6F, -9.2F, 8.0F, 2.0F, 4.0F, CubeDeformation.NONE)
                        .texOffs(24, 18).addBox(-5.0F, 21.6F, -9.8F, 10.0F, 1.0F, 2.0F, CubeDeformation.NONE)
                        .texOffs(0, 24).addBox(-3.2F, 17.2F, -3.5F, 6.4F, 2.8F, 6.8F, CubeDeformation.NONE)
                        .texOffs(28, 24).addBox(-4.5F, 19.0F, 3.2F, 9.0F, 2.0F, 4.4F, CubeDeformation.NONE)
                        .texOffs(28, 34).addBox(-1.2F, 16.8F, 1.0F, 2.4F, 1.0F, 3.0F, CubeDeformation.NONE)
                        .texOffs(0, 34).addBox(-5.0F, 16.6F, 5.8F, 10.0F, 0.9F, 2.8F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(-2.0F, 17.3F, 6.2F, 0.9F, 2.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(1.1F, 17.3F, 6.2F, 0.9F, 2.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(44, 34).addBox(-1.2F, 20.4F, 6.8F, 2.4F, 1.8F, 1.8F, new CubeDeformation(-0.15F)),
                PartPose.ZERO
        );

        // 3. FASTBACK (Porsche 911 GT3, Mazda RX-7 FD)
        chassis.addOrReplaceChild(CarVariant.BodyStyle.FASTBACK.getPartName(),
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.4F, 19.6F, -7.2F, 8.8F, 2.8F, 14.4F, CubeDeformation.NONE)
                        .texOffs(0, 18).addBox(-4.2F, 19.2F, -8.3F, 8.4F, 2.2F, 3.8F, CubeDeformation.NONE)
                        .texOffs(24, 18).addBox(-4.8F, 21.6F, -8.8F, 9.6F, 1.0F, 2.0F, CubeDeformation.NONE)
                        .texOffs(0, 24).addBox(-3.5F, 16.6F, -2.4F, 7.0F, 3.0F, 6.4F, CubeDeformation.NONE)
                        .texOffs(28, 24).addBox(-3.8F, 18.0F, 3.2F, 7.6F, 2.0F, 3.8F, CubeDeformation.NONE)
                        .texOffs(0, 34).addBox(-5.2F, 15.0F, 5.2F, 10.4F, 0.9F, 2.6F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(-2.6F, 15.8F, 5.8F, 0.8F, 3.2F, 1.0F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(1.8F, 15.8F, 5.8F, 0.8F, 3.2F, 1.0F, CubeDeformation.NONE)
                        .texOffs(44, 34).addBox(-1.9F, 20.8F, 6.5F, 1.7F, 1.7F, 1.8F, new CubeDeformation(-0.2F))
                        .texOffs(44, 34).addBox(0.2F, 20.8F, 6.5F, 1.7F, 1.7F, 1.8F, new CubeDeformation(-0.2F)),
                PartPose.ZERO
        );

        // 4. WEDGE (Lamborghini Aventador, Ferrari F40, Audi R8 V10)
        chassis.addOrReplaceChild(CarVariant.BodyStyle.WEDGE.getPartName(),
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.8F, 20.1F, -7.8F, 9.6F, 2.4F, 15.4F, CubeDeformation.NONE)
                        .texOffs(0, 18).addBox(-4.2F, 20.2F, -9.8F, 8.4F, 1.8F, 4.0F, CubeDeformation.NONE)
                        .texOffs(24, 18).addBox(-5.2F, 21.6F, -10.3F, 10.4F, 1.0F, 2.0F, CubeDeformation.NONE)
                        .texOffs(0, 24).addBox(-3.6F, 17.8F, -3.6F, 7.2F, 2.4F, 7.0F, CubeDeformation.NONE)
                        .texOffs(28, 24).addBox(-4.6F, 19.0F, 3.0F, 9.2F, 1.8F, 4.6F, CubeDeformation.NONE)
                        .texOffs(0, 34).addBox(-5.8F, 16.4F, 5.8F, 11.6F, 0.9F, 2.6F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(-4.4F, 17.1F, 6.2F, 0.9F, 2.6F, 1.0F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(3.5F, 17.1F, 6.2F, 0.9F, 2.6F, 1.0F, CubeDeformation.NONE)
                        .texOffs(44, 34).addBox(-2.2F, 20.6F, 6.9F, 2.0F, 1.8F, 1.8F, new CubeDeformation(-0.15F))
                        .texOffs(44, 34).addBox(0.2F, 20.6F, 6.9F, 2.0F, 1.8F, 1.8F, new CubeDeformation(-0.15F)),
                PartPose.ZERO
        );

        // 5. F1_OPEN_WHEEL (Formula 1 Racer)
        chassis.addOrReplaceChild(CarVariant.BodyStyle.F1_OPEN_WHEEL.getPartName(),
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-2.2F, 19.8F, -8.5F, 4.4F, 2.6F, 16.0F, CubeDeformation.NONE)
                        .texOffs(28, 24).addBox(-4.2F, 20.0F, -2.4F, 8.4F, 2.4F, 5.8F, CubeDeformation.NONE)
                        .texOffs(0, 18).addBox(-1.4F, 20.5F, -11.4F, 2.8F, 1.5F, 4.0F, CubeDeformation.NONE)
                        .texOffs(24, 18).addBox(-5.8F, 21.4F, -11.6F, 11.6F, 0.9F, 2.4F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(-5.9F, 20.4F, -11.6F, 0.7F, 1.8F, 2.4F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(5.2F, 20.4F, -11.6F, 0.7F, 1.8F, 2.4F, CubeDeformation.NONE)
                        .texOffs(0, 24).addBox(-1.6F, 17.6F, -0.6F, 3.2F, 2.2F, 3.6F, CubeDeformation.NONE)
                        .texOffs(28, 34).addBox(-1.3F, 16.8F, 1.2F, 2.6F, 2.8F, 3.8F, CubeDeformation.NONE)
                        .texOffs(0, 34).addBox(-4.2F, 15.2F, 6.2F, 8.4F, 1.2F, 2.4F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(-4.4F, 15.0F, 6.0F, 0.7F, 4.4F, 2.6F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(3.7F, 15.0F, 6.0F, 0.7F, 4.4F, 2.6F, CubeDeformation.NONE)
                        .texOffs(44, 34).addBox(-1.0F, 20.4F, 7.0F, 2.0F, 1.8F, 1.8F, new CubeDeformation(-0.2F)),
                PartPose.ZERO
        );

        // 6. BUGATTI_GT (Bugatti Chiron)
        chassis.addOrReplaceChild(CarVariant.BodyStyle.BUGATTI_GT.getPartName(),
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.8F, 19.4F, -7.8F, 9.6F, 3.0F, 15.6F, CubeDeformation.NONE)
                        .texOffs(0, 18).addBox(-4.2F, 19.3F, -9.2F, 8.4F, 2.4F, 4.0F, CubeDeformation.NONE)
                        .texOffs(24, 18).addBox(-5.0F, 21.6F, -9.5F, 10.0F, 1.0F, 2.0F, CubeDeformation.NONE)
                        .texOffs(0, 24).addBox(-3.6F, 16.9F, -2.8F, 7.2F, 2.8F, 7.4F, CubeDeformation.NONE)
                        .texOffs(28, 24).addBox(-4.6F, 18.6F, 3.8F, 9.2F, 2.0F, 4.2F, CubeDeformation.NONE)
                        .texOffs(28, 34).addBox(-0.6F, 16.6F, -1.5F, 1.2F, 1.8F, 8.0F, CubeDeformation.NONE)
                        .texOffs(0, 34).addBox(-4.8F, 17.2F, 6.0F, 9.6F, 0.8F, 2.4F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(-2.8F, 17.8F, 6.4F, 0.8F, 1.4F, 0.9F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(2.0F, 17.8F, 6.4F, 0.8F, 1.4F, 0.9F, CubeDeformation.NONE)
                        .texOffs(44, 34).addBox(-3.2F, 20.6F, 7.0F, 2.2F, 1.8F, 1.8F, new CubeDeformation(-0.15F))
                        .texOffs(44, 34).addBox(1.0F, 20.6F, 7.0F, 2.2F, 1.8F, 1.8F, new CubeDeformation(-0.15F)),
                PartPose.ZERO
        );

        // 7. JDM_DRIFT (Skyline GT-R R34, Supra MK4, Civic Type R, Subaru WRX STI)
        // Boxy muscular tuner coupe with intercooler front lip, hood vent, tall wide GT wing & big drift cannon exhaust!
        chassis.addOrReplaceChild(CarVariant.BodyStyle.JDM_DRIFT.getPartName(),
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.6F, 19.4F, -7.6F, 9.2F, 3.1F, 15.2F, CubeDeformation.NONE)
                        .texOffs(0, 18).addBox(-4.4F, 19.3F, -8.8F, 8.8F, 2.4F, 3.8F, CubeDeformation.NONE)
                        .texOffs(24, 18).addBox(-5.1F, 21.5F, -9.4F, 10.2F, 1.0F, 2.0F, CubeDeformation.NONE)
                        // Upright JDM greenhouse cabin
                        .texOffs(0, 24).addBox(-3.7F, 16.4F, -2.2F, 7.4F, 3.2F, 6.6F, CubeDeformation.NONE)
                        // Flat rear trunk deck
                        .texOffs(28, 24).addBox(-4.4F, 18.8F, 4.2F, 8.8F, 2.0F, 3.4F, CubeDeformation.NONE)
                        // Hood intercooler vent scoop
                        .texOffs(28, 34).addBox(-1.8F, 18.7F, -6.6F, 3.6F, 0.8F, 2.6F, CubeDeformation.NONE)
                        // Tall boxy JDM tuner wing + thick side uprights
                        .texOffs(0, 34).addBox(-5.4F, 15.2F, 5.6F, 10.8F, 1.0F, 2.4F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(-4.2F, 16.0F, 6.0F, 0.9F, 3.0F, 1.2F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(3.3F, 16.0F, 6.0F, 0.9F, 3.0F, 1.2F, CubeDeformation.NONE)
                        // Large angled JDM titanium exhaust cannon
                        .texOffs(44, 34).addBox(1.2F, 20.6F, 6.9F, 2.3F, 2.0F, 2.0F, new CubeDeformation(-0.15F)),
                PartPose.ZERO
        );

        // 8. LE_MANS_PROTO (Aston Martin Valkyrie AMR, Pagani Huayra R)
        // Ultra-low sculpted LMP1/track-only hypercar with teardrop cockpit, dorsal shark-fin & full-width aero wing!
        chassis.addOrReplaceChild(CarVariant.BodyStyle.LE_MANS_PROTO.getPartName(),
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.7F, 20.2F, -8.2F, 9.4F, 2.2F, 16.0F, CubeDeformation.NONE)
                        .texOffs(0, 18).addBox(-3.6F, 19.9F, -10.2F, 7.2F, 1.8F, 4.2F, CubeDeformation.NONE)
                        .texOffs(24, 18).addBox(-5.4F, 21.5F, -10.8F, 10.8F, 0.9F, 2.2F, CubeDeformation.NONE)
                        // Narrow fighter-jet teardrop canopy
                        .texOffs(0, 24).addBox(-2.8F, 17.5F, -3.4F, 5.6F, 2.7F, 6.6F, CubeDeformation.NONE)
                        // Sculpted rear wheel-arch tunnels
                        .texOffs(28, 24).addBox(-4.7F, 19.1F, 3.2F, 9.4F, 1.9F, 4.6F, CubeDeformation.NONE)
                        // Iconic LMP1 vertical aerodynamic shark fin!
                        .texOffs(28, 34).addBox(-0.5F, 16.0F, 1.4F, 1.0F, 3.6F, 5.6F, CubeDeformation.NONE)
                        // Full-width Le Mans rear wing with tall endplates
                        .texOffs(0, 34).addBox(-5.6F, 15.6F, 6.2F, 11.2F, 0.9F, 2.6F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(-5.6F, 15.6F, 6.0F, 0.8F, 4.0F, 2.8F, CubeDeformation.NONE)
                        .texOffs(40, 34).addBox(4.8F, 15.6F, 6.0F, 0.8F, 4.0F, 2.8F, CubeDeformation.NONE)
                        // Center quad high-exit exhaust
                        .texOffs(44, 34).addBox(-1.6F, 19.8F, 7.2F, 3.2F, 1.8F, 1.6F, new CubeDeformation(-0.15F)),
                PartPose.ZERO
        );

        // 9. TWIN_MILL (Legendary Hot Wheels Twin Mill — long bullet nose + twin side-by-side blown V8 engines!)
        chassis.addOrReplaceChild(CarVariant.BodyStyle.TWIN_MILL.getPartName(),
                CubeListBuilder.create()
                        // Long sleek Hot Wheels show-rod body
                        .texOffs(0, 0).addBox(-4.6F, 19.8F, -8.4F, 9.2F, 2.6F, 16.4F, CubeDeformation.NONE)
                        .texOffs(0, 18).addBox(-4.2F, 19.9F, -10.4F, 8.4F, 2.0F, 4.2F, CubeDeformation.NONE)
                        .texOffs(24, 18).addBox(-4.8F, 21.6F, -10.8F, 9.6F, 0.9F, 2.0F, CubeDeformation.NONE)
                        // Rear-set low bubble cockpit behind the twin engines!
                        .texOffs(0, 24).addBox(-3.3F, 17.4F, 0.4F, 6.6F, 2.5F, 5.6F, CubeDeformation.NONE)
                        .texOffs(28, 24).addBox(-4.5F, 18.8F, 4.4F, 9.0F, 1.9F, 3.6F, CubeDeformation.NONE)
                        // Iconic TWIN side-by-side exposed blown chrome V8 superchargers!
                        .texOffs(28, 34).addBox(-3.6F, 16.8F, -6.6F, 2.6F, 3.2F, 4.8F, CubeDeformation.NONE)
                        .texOffs(28, 34).addBox(1.0F, 16.8F, -6.6F, 2.6F, 3.2F, 4.8F, CubeDeformation.NONE)
                        // Subtle ducktail rear lip spoiler
                        .texOffs(0, 34).addBox(-4.6F, 18.2F, 6.6F, 9.2F, 0.9F, 1.8F, CubeDeformation.NONE)
                        // Quad show-rod rear pipes
                        .texOffs(44, 34).addBox(-3.2F, 20.6F, 7.2F, 2.2F, 1.8F, 1.8F, new CubeDeformation(-0.15F))
                        .texOffs(44, 34).addBox(1.0F, 20.6F, 7.2F, 2.2F, 1.8F, 1.8F, new CubeDeformation(-0.15F)),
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
        CarVariant.BodyStyle activeStyle = variant.getBodyStyle();
        for (Map.Entry<CarVariant.BodyStyle, ModelPart> entry : this.bodyGroups.entrySet()) {
            entry.getValue().visible = (entry.getKey() == activeStyle);
        }
        this.antenna.visible = showAntenna;

        boolean openWheel = activeStyle == CarVariant.BodyStyle.F1_OPEN_WHEEL;
        float frontX = openWheel ? 5.2F : 4.9F;
        float frontZ = openWheel ? -6.4F : -5.2F;
        float rearX = openWheel ? 5.3F : 5.1F;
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

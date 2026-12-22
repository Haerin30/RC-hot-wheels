package com.rchotwheels.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.entity.MilitaryVariant;
import com.rchotwheels.entity.RcMilitaryEntity;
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

/**
 * Custom 3D armored tracked hull + rotating turret model for RC Tanks (Abrams, Tiger I)
 * and Radar-Guided SPAAs (Gepard Twin-35mm, ZSU-23-4 Shilka Quad-23mm)!
 */
public class RcMilitaryModel extends EntityModel<RcMilitaryEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(RcHotWheelsMod.id("rc_military"), "main");

    private final ModelPart root;
    private final ModelPart hull;
    private final ModelPart turret;
    private final ModelPart tankBarrel;
    private final ModelPart spaaTwinBarrels;
    private final ModelPart spaaQuadBarrels;
    private final ModelPart radarDish;

    public RcMilitaryModel(ModelPart root) {
        this.root = root;
        this.hull = root.getChild("hull");
        this.turret = root.getChild("turret");
        this.tankBarrel = this.turret.getChild("tank_barrel");
        this.spaaTwinBarrels = this.turret.getChild("spaa_twin_barrels");
        this.spaaQuadBarrels = this.turret.getChild("spaa_quad_barrels");
        this.radarDish = this.turret.getChild("radar_dish");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot();

        // Armored tracked hull (centered at ground y=24)
        PartDefinition hull = part.addOrReplaceChild("hull",
                CubeListBuilder.create()
                        // Main armored lower & upper hull
                        .texOffs(0, 0).addBox(-5.0F, 18.2F, -8.5F, 10.0F, 3.8F, 17.0F, CubeDeformation.NONE)
                        // Sloped front glacis plate
                        .texOffs(0, 21).addBox(-4.6F, 18.8F, -10.2F, 9.2F, 2.6F, 3.0F, CubeDeformation.NONE)
                        // Rear armored engine deck
                        .texOffs(26, 21).addBox(-4.5F, 17.8F, 3.8F, 9.0F, 1.4F, 4.6F, CubeDeformation.NONE)
                        // Left & Right armored rubber/steel caterpillar treads + side skirts!
                        .texOffs(0, 28).addBox(-6.6F, 19.2F, -8.8F, 2.2F, 4.8F, 17.6F, CubeDeformation.NONE)
                        .texOffs(0, 28).addBox(4.4F, 19.2F, -8.8F, 2.2F, 4.8F, 17.6F, CubeDeformation.NONE)
                        // Whip RC antenna
                        .texOffs(52, 0).addBox(3.6F, 10.5F, 5.5F, 0.8F, 7.5F, 0.8F, CubeDeformation.NONE),
                PartPose.ZERO
        );

        // Rotating turret pivoted at center of hull (y = 18.0)
        PartDefinition turret = part.addOrReplaceChild("turret",
                CubeListBuilder.create()
                        // Sloped armored turret body
                        .texOffs(0, 50).addBox(-4.2F, -3.4F, -4.6F, 8.4F, 3.6F, 9.2F, CubeDeformation.NONE)
                        // Commander cupola hatch
                        .texOffs(36, 50).addBox(1.2F, -4.4F, -1.2F, 2.4F, 1.2F, 2.4F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 18.2F, -0.4F)
        );

        // 1. Main Battle Tank long cannon barrel + bore evacuator + muzzle brake
        turret.addOrReplaceChild("tank_barrel",
                CubeListBuilder.create()
                        .texOffs(38, 28).addBox(-0.9F, -2.2F, -14.8F, 1.8F, 1.8F, 10.6F, CubeDeformation.NONE)
                        .texOffs(38, 41).addBox(-1.3F, -2.6F, -10.5F, 2.6F, 2.6F, 3.0F, CubeDeformation.NONE)
                        .texOffs(50, 41).addBox(-1.3F, -2.5F, -15.6F, 2.6F, 2.4F, 1.4F, CubeDeformation.NONE),
                PartPose.ZERO
        );

        // 2. Gepard SPAA Twin-35mm side-mounted elevated autocannons!
        turret.addOrReplaceChild("spaa_twin_barrels",
                CubeListBuilder.create()
                        .texOffs(38, 28).addBox(-5.2F, -2.6F, -12.0F, 1.4F, 1.4F, 10.0F, CubeDeformation.NONE)
                        .texOffs(38, 28).addBox(3.8F, -2.6F, -12.0F, 1.4F, 1.4F, 10.0F, CubeDeformation.NONE)
                        .texOffs(50, 41).addBox(-5.6F, -3.2F, -3.0F, 2.0F, 2.6F, 3.4F, CubeDeformation.NONE)
                        .texOffs(50, 41).addBox(3.6F, -3.2F, -3.0F, 2.0F, 2.6F, 3.4F, CubeDeformation.NONE),
                PartPose.rotation(0.20F, 0.0F, 0.0F)
        );

        // 3. ZSU-23-4 Shilka Quad-23mm central autocannon bank!
        turret.addOrReplaceChild("spaa_quad_barrels",
                CubeListBuilder.create()
                        .texOffs(38, 28).addBox(-2.6F, -3.0F, -11.4F, 1.1F, 1.1F, 8.6F, CubeDeformation.NONE)
                        .texOffs(38, 28).addBox(-1.1F, -3.0F, -11.4F, 1.1F, 1.1F, 8.6F, CubeDeformation.NONE)
                        .texOffs(38, 28).addBox(0.2F, -3.0F, -11.4F, 1.1F, 1.1F, 8.6F, CubeDeformation.NONE)
                        .texOffs(38, 28).addBox(1.7F, -3.0F, -11.4F, 1.1F, 1.1F, 8.6F, CubeDeformation.NONE),
                PartPose.rotation(0.22F, 0.0F, 0.0F)
        );

        // Actively spinning SPAA surveillance radar dish mounted atop the turret!
        turret.addOrReplaceChild("radar_dish",
                CubeListBuilder.create()
                        .texOffs(48, 50).addBox(-0.6F, -2.4F, -0.6F, 1.2F, 2.4F, 1.2F, CubeDeformation.NONE)
                        .texOffs(46, 55).addBox(-3.8F, -4.4F, -0.6F, 7.6F, 2.2F, 1.2F, CubeDeformation.NONE),
                PartPose.offset(0.0F, -3.4F, 2.4F)
        );

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(RcMilitaryEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        MilitaryVariant.VehicleClass vc = entity.getVariant().getVehicleClass();
        this.tankBarrel.visible = (vc == MilitaryVariant.VehicleClass.TANK);
        this.spaaTwinBarrels.visible = (vc == MilitaryVariant.VehicleClass.SPAA_TWIN);
        this.spaaQuadBarrels.visible = (vc == MilitaryVariant.VehicleClass.SPAA_QUAD);
        this.radarDish.visible = vc.isSpaa();

        float partialTick = ageInTicks - entity.tickCount;
        float hullYaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        float turretYaw = Mth.rotLerp(partialTick, entity.prevTurretYaw, entity.getTurretYaw());
        this.turret.yRot = Mth.wrapDegrees(turretYaw - hullYaw) * Mth.DEG_TO_RAD;

        // Crisp barrel recoil kickback on fire!
        float recoil = entity.getRecoilTicks() > 0 ? (entity.getRecoilTicks() / 7.0F) * 1.4F : 0.0F;
        this.tankBarrel.z = recoil;
        this.spaaTwinBarrels.z = recoil * 0.7F;
        this.spaaQuadBarrels.z = recoil * 0.7F;

        // Spinning radar dish on SPAAs!
        this.radarDish.yRot = Mth.lerp(partialTick, entity.prevRadarSpin, entity.radarSpin);

        // Subtle diesel vibration when moving
        float speed = Math.abs(entity.getSyncedSpeed());
        this.hull.y = speed > 0.05F ? Mth.sin(ageInTicks * 2.2F) * 0.08F : 0.0F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}

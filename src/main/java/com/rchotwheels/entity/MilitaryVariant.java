package com.rchotwheels.entity;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.Locale;

/**
 * Collectible RC Military Vehicles (Main Battle Tanks & Radar-Guided SPAAs).
 * Every vehicle has 4 full lives (8 internal armor pips):
 * - Tanks fire heavy explosive shells (2 pips = 1 full life per direct/splash hit, slower reload).
 * - SPAAs fire rapid twin/quad AA tracer bursts (1 pip = 0.5 life per hit, fast fire rate & spinning radar!).
 */
public enum MilitaryVariant {
    ABRAMS_TANK(
            "abrams_tank", "M1A2 Abrams", "rc_tank_abrams",
            VehicleClass.TANK, ChatFormatting.GOLD, "Main Battle Tank",
            0.44F, 0.62F, 0.032F, 6.2F,
            20, 2, 1.45F, 1.35F, 18,
            0xC8B27A, 0x4A5438
    ),
    TIGER_TANK(
            "tiger_tank", "Tiger I Heavy", "rc_tank_tiger",
            VehicleClass.TANK, ChatFormatting.GRAY, "Heavy Tank",
            0.41F, 0.58F, 0.029F, 5.8F,
            22, 2, 1.40F, 1.50F, 18,
            0x5E666E, 0x2E343B
    ),
    GEPARD_SPAA(
            "gepard_spaa", "Gepard SPAA", "rc_spaa_gepard",
            VehicleClass.SPAA_TWIN, ChatFormatting.GREEN, "Twin-35mm SPAA",
            0.48F, 0.68F, 0.036F, 7.0F,
            7, 1, 1.85F, 0.65F, 20,
            0x4C6B3C, 0x2A3624
    ),
    SHILKA_SPAA(
            "shilka_spaa", "ZSU-23 Shilka", "rc_spaa_shilka",
            VehicleClass.SPAA_QUAD, ChatFormatting.DARK_GREEN, "Quad-23mm SPAA",
            0.47F, 0.66F, 0.035F, 7.2F,
            5, 1, 1.90F, 0.55F, 20,
            0x5A6E38, 0x3A3826
    );

    public enum VehicleClass {
        TANK,
        SPAA_TWIN,
        SPAA_QUAD;

        public boolean isSpaa() {
            return this == SPAA_TWIN || this == SPAA_QUAD;
        }
    }

    private final String id;
    private final String shortName;
    private final String itemId;
    private final VehicleClass vehicleClass;
    private final ChatFormatting color;
    private final String roleLabel;
    private final float maxNormalSpeed;
    private final float maxBoostSpeed;
    private final float acceleration;
    private final float turnRate;
    private final int reloadTicks;
    private final int damagePips; // 2 pips = 1 full life; 1 pip = 0.5 life (2 SPAA hits = 1 full life)
    private final float projectileSpeed;
    private final float splashRadius;
    private final int tradeEmeraldCost;
    private final int primaryColor;
    private final int accentColor;
    private final ResourceLocation texture;

    MilitaryVariant(String id, String shortName, String itemId,
                    VehicleClass vehicleClass, ChatFormatting color, String roleLabel,
                    float maxNormalSpeed, float maxBoostSpeed, float acceleration, float turnRate,
                    int reloadTicks, int damagePips, float projectileSpeed, float splashRadius,
                    int tradeEmeraldCost, int primaryColor, int accentColor) {
        this.id = id;
        this.shortName = shortName;
        this.itemId = itemId;
        this.vehicleClass = vehicleClass;
        this.color = color;
        this.roleLabel = roleLabel;
        this.maxNormalSpeed = maxNormalSpeed;
        this.maxBoostSpeed = maxBoostSpeed;
        this.acceleration = acceleration;
        this.turnRate = turnRate;
        this.reloadTicks = reloadTicks;
        this.damagePips = damagePips;
        this.projectileSpeed = projectileSpeed;
        this.splashRadius = splashRadius;
        this.tradeEmeraldCost = tradeEmeraldCost;
        this.primaryColor = primaryColor;
        this.accentColor = accentColor;
        this.texture = RcHotWheelsMod.id("textures/entity/rc_military_" + id + ".png");
    }

    public String getId() {
        return id;
    }

    public String getShortName() {
        return shortName;
    }

    public String getItemId() {
        return itemId;
    }

    public VehicleClass getVehicleClass() {
        return vehicleClass;
    }

    public boolean isSpaa() {
        return vehicleClass.isSpaa();
    }

    public ChatFormatting getColor() {
        return color;
    }

    public String getRoleLabel() {
        return roleLabel;
    }

    public float getMaxNormalSpeed() {
        return maxNormalSpeed;
    }

    public float getMaxBoostSpeed() {
        return maxBoostSpeed;
    }

    public float getAcceleration() {
        return acceleration;
    }

    public float getTurnRate() {
        return turnRate;
    }

    public int getReloadTicks() {
        return reloadTicks;
    }

    public int getDamagePips() {
        return damagePips;
    }

    public float getProjectileSpeed() {
        return projectileSpeed;
    }

    public float getSplashRadius() {
        return splashRadius;
    }

    public int getTradeEmeraldCost() {
        return tradeEmeraldCost;
    }

    public int getPrimaryColor() {
        return primaryColor;
    }

    public int getAccentColor() {
        return accentColor;
    }

    public ResourceLocation getTexture() {
        return texture;
    }

    public Item getVehicleItem() {
        return ModItems.getMilitaryItem(this);
    }

    public static MilitaryVariant byId(String id) {
        if (id == null || id.isEmpty()) {
            return ABRAMS_TANK;
        }
        String norm = id.toLowerCase(Locale.ROOT);
        for (MilitaryVariant v : values()) {
            if (v.id.equals(norm)) {
                return v;
            }
        }
        return ABRAMS_TANK;
    }
}

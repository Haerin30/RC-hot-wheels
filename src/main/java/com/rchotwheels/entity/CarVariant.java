package com.rchotwheels.entity;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.Locale;

/**
 * All 22 collectible RC Hot Wheels castings across Common, Rare, Epic, and Legendary tiers,
 * each with distinct 3D body silhouette, handling stats, engine pitch, trade price, and mystery pack weight!
 */
public enum CarVariant {
    // ===== COMMON (5 castings — 40% total Mystery Pack pool: 80 each) =====
    FLAME_RUNNER(
            "flame_runner", "Flame Runner", "rc_hotwheels_car", "carded_flame_runner",
            BodyStyle.MUSCLE, ChatFormatting.RED, "Common",
            0.72F, 1.05F, 0.042F, 8.6F, 1.00F, 0.88F, 8, 80,
            0xE01C1C, 0xFF7B00
    ),
    HONDA_CIVIC(
            "honda_civic", "Civic Type R", "rc_car_civic", "carded_civic",
            BodyStyle.JDM_DRIFT, ChatFormatting.WHITE, "Common",
            0.73F, 1.06F, 0.044F, 9.2F, 0.96F, 1.12F, 8, 80,
            0xECEFF4, 0xD91E2A
    ),
    MUSTANG_GT(
            "mustang_gt", "Mustang GT", "rc_car_mustang", "carded_mustang",
            BodyStyle.MUSCLE, ChatFormatting.BLUE, "Common",
            0.74F, 1.08F, 0.044F, 8.5F, 0.98F, 0.85F, 9, 80,
            0x1E78E6, 0xF5F7FA
    ),
    CAMARO_SS(
            "camaro_ss", "Camaro SS", "rc_car_camaro", "carded_camaro",
            BodyStyle.MUSCLE, ChatFormatting.YELLOW, "Common",
            0.74F, 1.07F, 0.043F, 8.7F, 0.98F, 0.87F, 9, 80,
            0xF2C21A, 0x1A1D24
    ),
    SUBARU_WRX(
            "subaru_wrx", "Subaru WRX", "rc_car_subaru", "carded_subaru",
            BodyStyle.JDM_DRIFT, ChatFormatting.DARK_AQUA, "Common",
            0.73F, 1.07F, 0.045F, 9.6F, 0.94F, 0.94F, 9, 80,
            0x1652C8, 0xF5C826
    ),

    // ===== RARE (7 castings — 35% total Mystery Pack pool: 50 each) =====
    MCLAREN(
            "mclaren", "McLaren P1", "rc_car_mclaren", "carded_mclaren",
            BodyStyle.HYPERCAR, ChatFormatting.GOLD, "Rare",
            0.78F, 1.14F, 0.047F, 9.2F, 0.85F, 1.02F, 12, 50,
            0xFF6B00, 0x20242C
    ),
    PORSCHE_GT(
            "porsche_gt", "Porsche GT3", "rc_car_porsche", "carded_porsche",
            BodyStyle.FASTBACK, ChatFormatting.AQUA, "Rare",
            0.76F, 1.12F, 0.045F, 9.5F, 0.90F, 1.06F, 12, 50,
            0x1D6CE0, 0xF2F4F8
    ),
    NISSAN_GTR(
            "nissan_gtr", "Skyline GT-R", "rc_car_gtr", "carded_gtr",
            BodyStyle.JDM_DRIFT, ChatFormatting.AQUA, "Rare",
            0.79F, 1.15F, 0.048F, 9.5F, 0.88F, 1.06F, 12, 50,
            0x1A5BE0, 0xD8E0EA
    ),
    TOYOTA_SUPRA(
            "toyota_supra", "Supra MK4", "rc_car_supra", "carded_supra",
            BodyStyle.JDM_DRIFT, ChatFormatting.GOLD, "Rare",
            0.78F, 1.16F, 0.048F, 9.3F, 0.86F, 1.04F, 12, 50,
            0xFF5514, 0x1D2028
    ),
    MAZDA_RX7(
            "mazda_rx7", "Mazda RX-7", "rc_car_rx7", "carded_rx7",
            BodyStyle.FASTBACK, ChatFormatting.YELLOW, "Rare",
            0.77F, 1.13F, 0.047F, 9.8F, 0.89F, 1.18F, 11, 50,
            0xF7D11E, 0x1E222B
    ),
    DODGE_CHALLENGER(
            "dodge_challenger", "Hellcat SRT", "rc_car_challenger", "carded_challenger",
            BodyStyle.MUSCLE, ChatFormatting.DARK_PURPLE, "Rare",
            0.80F, 1.16F, 0.050F, 8.6F, 0.92F, 0.84F, 12, 50,
            0x6E26B8, 0x191B22
    ),
    AUDI_R8(
            "audi_r8", "Audi R8 V10", "rc_car_audi_r8", "carded_audi_r8",
            BodyStyle.WEDGE, ChatFormatting.GRAY, "Rare",
            0.79F, 1.15F, 0.048F, 9.4F, 0.88F, 1.08F, 13, 50,
            0x8E96A4, 0xD61E2A
    ),

    // ===== EPIC (6 castings — 18% total Mystery Pack pool: 30 each) =====
    LAMBORGHINI(
            "lamborghini", "Lamborghini", "rc_car_lamborghini", "carded_lamborghini",
            BodyStyle.WEDGE, ChatFormatting.GREEN, "Epic",
            0.82F, 1.20F, 0.052F, 9.0F, 0.95F, 1.10F, 16, 30,
            0x7EE018, 0x1A1C22
    ),
    F1_RACER(
            "f1_racer", "Formula 1", "rc_car_f1", "carded_f1",
            BodyStyle.F1_OPEN_WHEEL, ChatFormatting.LIGHT_PURPLE, "Epic",
            0.86F, 1.26F, 0.055F, 10.4F, 0.90F, 1.24F, 18, 30,
            0xD81824, 0xF5F5F5
    ),
    FERRARI_F40(
            "ferrari_f40", "Ferrari F40", "rc_car_ferrari_f40", "carded_ferrari_f40",
            BodyStyle.WEDGE, ChatFormatting.RED, "Epic",
            0.84F, 1.23F, 0.053F, 9.4F, 0.88F, 1.13F, 17, 30,
            0xDC141E, 0xF7D224
    ),
    FORD_GT(
            "ford_gt", "Ford GT LM", "rc_car_ford_gt", "carded_ford_gt",
            BodyStyle.HYPERCAR, ChatFormatting.AQUA, "Epic",
            0.83F, 1.22F, 0.052F, 9.5F, 0.87F, 1.03F, 16, 30,
            0x4CC2F0, 0xFF6E1A
    ),
    ASTON_VALKYRIE(
            "aston_valkyrie", "Valkyrie AMR", "rc_car_valkyrie", "carded_valkyrie",
            BodyStyle.LE_MANS_PROTO, ChatFormatting.DARK_GREEN, "Epic",
            0.85F, 1.25F, 0.054F, 10.0F, 0.86F, 1.20F, 18, 30,
            0x0E6B4B, 0xC6F226
    ),
    CORVETTE_Z06(
            "corvette_z06", "Corvette Z06", "rc_car_corvette", "carded_corvette",
            BodyStyle.HYPERCAR, ChatFormatting.RED, "Epic",
            0.82F, 1.21F, 0.052F, 9.3F, 0.88F, 1.14F, 16, 30,
            0xE62228, 0x1E222A
    ),

    // ===== LEGENDARY (4 castings — 7% total Mystery Pack pool: 18/18/17/17) =====
    BUGATTI(
            "bugatti", "Bugatti Chiron", "rc_car_bugatti", "carded_bugatti",
            BodyStyle.BUGATTI_GT, ChatFormatting.YELLOW, "Legendary",
            0.90F, 1.34F, 0.058F, 9.4F, 0.82F, 0.96F, 24, 18,
            0x1248B8, 0x161A26
    ),
    KOENIGSEGG_JESKO(
            "koenigsegg_jesko", "Jesko Absolut", "rc_car_jesko", "carded_jesko",
            BodyStyle.HYPERCAR, ChatFormatting.YELLOW, "Legendary",
            0.92F, 1.36F, 0.059F, 9.6F, 0.80F, 1.15F, 26, 18,
            0xF0F4FA, 0x8CFF26
    ),
    PAGANI_HUAYRA(
            "pagani_huayra", "Pagani Huayra", "rc_car_pagani", "carded_pagani",
            BodyStyle.LE_MANS_PROTO, ChatFormatting.GOLD, "Legendary",
            0.89F, 1.33F, 0.057F, 10.1F, 0.82F, 1.22F, 25, 17,
            0xB8C2D0, 0xF5B820
    ),
    HOTWHEELS_TWIN_MILL(
            "twin_mill", "Twin Mill Gold", "rc_car_twin_mill", "carded_twin_mill",
            BodyStyle.TWIN_MILL, ChatFormatting.GOLD, "Legendary",
            0.91F, 1.35F, 0.060F, 9.5F, 0.78F, 0.90F, 26, 17,
            0xF2B418, 0xE6EEF8
    );

    public enum BodyStyle {
        MUSCLE("muscle"),
        HYPERCAR("hypercar"),
        FASTBACK("fastback"),
        WEDGE("wedge"),
        F1_OPEN_WHEEL("f1"),
        BUGATTI_GT("bugatti"),
        JDM_DRIFT("jdm"),
        LE_MANS_PROTO("lemans"),
        TWIN_MILL("twin_mill");

        private final String partSuffix;

        BodyStyle(String partSuffix) {
            this.partSuffix = partSuffix;
        }

        public String getPartName() {
            return "body_" + partSuffix;
        }
    }

    private final String id;
    private final String shortName;
    private final String carItemId;
    private final String cardedItemId;
    private final BodyStyle bodyStyle;
    private final ChatFormatting rarityColor;
    private final String rarityLabel;
    private final float maxNormalSpeed;
    private final float maxBoostSpeed;
    private final float acceleration;
    private final float turnRate;
    private final float boostDrainMultiplier;
    private final float enginePitchFactor;
    private final int tradeEmeraldCost;
    private final int mysteryWeight;
    private final int primaryColor;
    private final int accentColor;
    private final ResourceLocation carTexture;
    private final ResourceLocation cardTexture;

    CarVariant(String id, String shortName, String carItemId, String cardedItemId,
               BodyStyle bodyStyle, ChatFormatting rarityColor, String rarityLabel,
               float maxNormalSpeed, float maxBoostSpeed, float acceleration,
               float turnRate, float boostDrainMultiplier, float enginePitchFactor,
               int tradeEmeraldCost, int mysteryWeight,
               int primaryColor, int accentColor) {
        this.id = id;
        this.shortName = shortName;
        this.carItemId = carItemId;
        this.cardedItemId = cardedItemId;
        this.bodyStyle = bodyStyle;
        this.rarityColor = rarityColor;
        this.rarityLabel = rarityLabel;
        this.maxNormalSpeed = maxNormalSpeed;
        this.maxBoostSpeed = maxBoostSpeed;
        this.acceleration = acceleration;
        this.turnRate = turnRate;
        this.boostDrainMultiplier = boostDrainMultiplier;
        this.enginePitchFactor = enginePitchFactor;
        this.tradeEmeraldCost = tradeEmeraldCost;
        this.mysteryWeight = mysteryWeight;
        this.primaryColor = primaryColor;
        this.accentColor = accentColor;
        this.carTexture = RcHotWheelsMod.id("textures/entity/rc_car_" + id + ".png");
        this.cardTexture = RcHotWheelsMod.id("textures/entity/card_back_" + id + ".png");
    }

    public String getId() {
        return id;
    }

    public String getShortName() {
        return shortName;
    }

    public String getCarItemId() {
        return carItemId;
    }

    public String getCardedItemId() {
        return cardedItemId;
    }

    public BodyStyle getBodyStyle() {
        return bodyStyle;
    }

    public ChatFormatting getRarityColor() {
        return rarityColor;
    }

    public String getRarityLabel() {
        return rarityLabel;
    }

    public boolean isLegendary() {
        return "Legendary".equals(this.rarityLabel);
    }

    public boolean isEpicOrBetter() {
        return "Epic".equals(this.rarityLabel) || isLegendary();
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

    public float getBoostDrainMultiplier() {
        return boostDrainMultiplier;
    }

    public float getEnginePitchFactor() {
        return enginePitchFactor;
    }

    public int getTradeEmeraldCost() {
        return tradeEmeraldCost;
    }

    public int getMysteryWeight() {
        return mysteryWeight;
    }

    public int getPrimaryColor() {
        return primaryColor;
    }

    public int getAccentColor() {
        return accentColor;
    }

    public ResourceLocation getCarTexture() {
        return carTexture;
    }

    public ResourceLocation getCardTexture() {
        return cardTexture;
    }

    public Item getLooseCarItem() {
        return ModItems.getCarItem(this);
    }

    public Item getCardedItem() {
        return ModItems.getCardedItem(this);
    }

    public static CarVariant byId(String id) {
        if (id == null || id.isEmpty()) {
            return FLAME_RUNNER;
        }
        String normalized = id.toLowerCase(Locale.ROOT);
        for (CarVariant variant : values()) {
            if (variant.id.equals(normalized)) {
                return variant;
            }
        }
        return FLAME_RUNNER;
    }
}

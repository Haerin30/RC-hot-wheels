package com.rchotwheels.entity;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.Locale;

public enum CarVariant {
    FLAME_RUNNER(
            "flame_runner",
            "rc_hotwheels_car",
            "carded_flame_runner",
            ChatFormatting.RED,
            "Common",
            0.72F, 1.05F, 0.042F, 8.6F, 1.0F,
            0xE01C1C, 0xFF7B00
    ),
    MCLAREN(
            "mclaren",
            "rc_car_mclaren",
            "carded_mclaren",
            ChatFormatting.GOLD,
            "Rare",
            0.78F, 1.14F, 0.047F, 9.2F, 0.85F,
            0xFF6B00, 0x20242C
    ),
    PORSCHE_GT(
            "porsche_gt",
            "rc_car_porsche",
            "carded_porsche",
            ChatFormatting.AQUA,
            "Rare",
            0.76F, 1.12F, 0.045F, 9.5F, 0.90F,
            0x1D6CE0, 0xF2F4F8
    ),
    LAMBORGHINI(
            "lamborghini",
            "rc_car_lamborghini",
            "carded_lamborghini",
            ChatFormatting.GREEN,
            "Epic",
            0.82F, 1.20F, 0.052F, 9.0F, 0.95F,
            0x7EE018, 0x1A1C22
    ),
    F1_RACER(
            "f1_racer",
            "rc_car_f1",
            "carded_f1",
            ChatFormatting.LIGHT_PURPLE,
            "Epic",
            0.86F, 1.26F, 0.055F, 10.4F, 0.90F,
            0xD81824, 0xF5F5F5
    ),
    BUGATTI(
            "bugatti",
            "rc_car_bugatti",
            "carded_bugatti",
            ChatFormatting.YELLOW,
            "Legendary",
            0.90F, 1.34F, 0.058F, 9.4F, 0.82F,
            0x1248B8, 0x161A26
    );

    private final String id;
    private final String carItemId;
    private final String cardedItemId;
    private final ChatFormatting rarityColor;
    private final String rarityLabel;
    private final float maxNormalSpeed;
    private final float maxBoostSpeed;
    private final float acceleration;
    private final float turnRate;
    private final float boostDrainMultiplier;
    private final int primaryColor;
    private final int accentColor;
    private final ResourceLocation carTexture;
    private final ResourceLocation cardTexture;

    CarVariant(String id, String carItemId, String cardedItemId,
               ChatFormatting rarityColor, String rarityLabel,
               float maxNormalSpeed, float maxBoostSpeed, float acceleration,
               float turnRate, float boostDrainMultiplier,
               int primaryColor, int accentColor) {
        this.id = id;
        this.carItemId = carItemId;
        this.cardedItemId = cardedItemId;
        this.rarityColor = rarityColor;
        this.rarityLabel = rarityLabel;
        this.maxNormalSpeed = maxNormalSpeed;
        this.maxBoostSpeed = maxBoostSpeed;
        this.acceleration = acceleration;
        this.turnRate = turnRate;
        this.boostDrainMultiplier = boostDrainMultiplier;
        this.primaryColor = primaryColor;
        this.accentColor = accentColor;
        this.carTexture = RcHotWheelsMod.id("textures/entity/rc_car_" + id + ".png");
        this.cardTexture = RcHotWheelsMod.id("textures/entity/card_back_" + id + ".png");
    }

    public String getId() {
        return id;
    }

    public String getCarItemId() {
        return carItemId;
    }

    public String getCardedItemId() {
        return cardedItemId;
    }

    public ChatFormatting getRarityColor() {
        return rarityColor;
    }

    public String getRarityLabel() {
        return rarityLabel;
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

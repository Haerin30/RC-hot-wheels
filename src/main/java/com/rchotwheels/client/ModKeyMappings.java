package com.rchotwheels.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public final class ModKeyMappings {
    public static final String CATEGORY = "key.categories.rchotwheels";

    public static final KeyMapping TOGGLE_RC_CAMERA = new KeyMapping(
            "key.rchotwheels.toggle_camera",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            CATEGORY
    );

    public static final KeyMapping RECALL_RC_CAR = new KeyMapping(
            "key.rchotwheels.recall_car",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            CATEGORY
    );

    private ModKeyMappings() {}
}
